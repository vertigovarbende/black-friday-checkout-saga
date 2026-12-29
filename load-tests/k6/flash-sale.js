import http from 'k6/http';
import { check, sleep } from 'k6';
import exec from 'k6/execution';
import { Counter } from 'k6/metrics';
import { CUSTOMERS, FLASH_PRODUCT, customerId, randomInt, randomProducts } from './lib/load-data.js';
import { awaitReady } from './lib/readiness.js';

// Flash sale (10 §2): tek üründe kısa, çok yoğun sıçrama; stok kapısı açık (09 §6). Yanında kapısız ürünlere
// normal siparişler: kapı onları etkiliyor mu? Kapı fazla satış yapmamalı: kabul edilen ≤ QUANTITY (eşik).
// Rate limit müşteri başına dakikada 10: 40 sn'lik koşuda RATE ~500'e kadar 5 000 müşteri yeter.
const RATE = Number(__ENV.RATE || 50);
const BG_RATE = Number(__ENV.BG_RATE || 5);
const QUANTITY = Number(__ENV.QUANTITY || 100);
const SALE_MINUTES = Number(__ENV.SALE_MINUTES || 5);
const ORDER_URL = __ENV.ORDER_SERVICE_URL || 'http://order-service:8081';
const PRODUCT_URL = __ENV.PRODUCT_SERVICE_URL || 'http://product-service:8082';
const READY_TIMEOUT_S = Number(__ENV.READY_TIMEOUT || 120);
const PROPAGATION_TIMEOUT_S = Number(__ENV.PROPAGATION_TIMEOUT || 60);
const ORDERS = 'POST /api/v1/orders';
const SOLD_OUT = 'ORD_024';

const scenarios = {
    flash: {
        executor: 'ramping-arrival-rate',
        exec: 'flash',
        startRate: 0,
        timeUnit: '1s',
        preAllocatedVUs: Math.max(10, RATE),
        maxVUs: Math.max(50, RATE * 4),
        stages: [
            { target: RATE, duration: '5s' },    // sıçrama
            { target: RATE, duration: '30s' },   // sürdürme
            { target: 0, duration: '5s' },       // soğuma
        ],
    },
};

if (BG_RATE > 0) {
    scenarios.background = {
        executor: 'constant-arrival-rate',
        exec: 'background',
        rate: BG_RATE,
        timeUnit: '1s',
        duration: '40s',
        preAllocatedVUs: Math.max(5, BG_RATE),
        maxVUs: Math.max(20, BG_RATE * 4),
    };
}

export const options = {
    scenarios,
    thresholds: {
        orderflow_flash_accepted: [`count<=${QUANTITY}`],
        [`http_req_failed{kind:flash}`]: ['rate<0.01'],
        [`http_req_duration{kind:flash,status:202}`]: ['max>=0'],
        [`http_req_duration{kind:flash,status:422}`]: ['max>=0'],
        ...(BG_RATE > 0 && {
            [`http_req_failed{kind:background}`]: ['rate<0.01'],
            [`http_req_duration{kind:background}`]: ['p(95)<500'],
        }),
    },
    summaryTrendStats: ['avg', 'med', 'p(95)', 'p(99)', 'max'],
    setupTimeout: `${2 * READY_TIMEOUT_S + PROPAGATION_TIMEOUT_S + 30}s`,
};

const accepted = new Counter('orderflow_flash_accepted');
const soldOut = new Counter('orderflow_flash_sold_out');
const rateLimited = new Counter('orderflow_rate_limited');
// Beklenmeyen cevaplar durum ve hata koduna göre (Prometheus'ta k6_orderflow_flash_unexpected_total{status, code}).
const unexpected = new Counter('orderflow_flash_unexpected');

function placeOrder(lines, kind, expected) {
    return http.post(`${ORDER_URL}/api/v1/orders`, JSON.stringify({ lines }), {
        headers: {
            'Content-Type': 'application/json',
            'X-User-Id': customerId(randomInt(1, CUSTOMERS)),
        },
        responseCallback: http.expectedStatuses(...expected),
        tags: { name: ORDERS, kind },
    });
}

function placeFlashOrder(kind) {
    return placeOrder([{ productId: FLASH_PRODUCT, quantity: 1 }], kind, [202, 422]);
}

function errorCode(res) {
    try {
        return res.json('code') || 'none';
    } catch (e) {
        return 'none';
    }
}

function isSoldOut(res) {
    return res.status === 422 && res.json('code') === SOLD_OUT;
}

// Satış şimdi başlar ve öncekinin yerine geçer (09 §6).
function startFlashSale(quantity) {
    const endsAt = new Date(Date.now() + SALE_MINUTES * 60 * 1000).toISOString();
    const res = http.put(`${PRODUCT_URL}/api/v1/products/${FLASH_PRODUCT}/flash-sale`, JSON.stringify({ quantity, endsAt }), {
        headers: { 'Content-Type': 'application/json' },
        responseCallback: http.expectedStatuses(200),
        tags: { name: 'PUT flash-sale' },
    });
    if (res.status !== 200) {
        exec.test.abort(`flash sale of ${quantity} not started: ${res.status} ${res.body}`);
    }
    return res.json('flashSale');
}

// Satış order-service'in kopyasına product.changed ile asenkron gelir; gelene kadar siparişler kapısız geçer.
// İlk ORD_024 kopyanın satışı bildiğini gösterir. Süre yayılma penceresi (250 ms çözünürlükle).
function awaitSoldOut(startedAt) {
    while (Date.now() - startedAt < PROPAGATION_TIMEOUT_S * 1000) {
        const res = placeFlashOrder('setup');
        if (isSoldOut(res)) {
            return Date.now() - startedAt;
        }
        if (res.status !== 202) {
            exec.test.abort(`unexpected warm-up order outcome: ${res.status} ${res.body}`);
        }
        sleep(0.25);
    }
    exec.test.abort(`warm-up flash sale not seen by order-service after ${PROPAGATION_TIMEOUT_S}s`);
}

// E2E'deki FlashSaleGateIT gibi: önce 1'lik satış tükenir, sonra asıl satış açılır. Asıl satışın yayılma
// penceresinde gelen siparişler tükenmiş eski kapıya takılır, kaydedilmez: kapı pencerede de aşılmaz.
export function setup() {
    awaitReady(ORDER_URL, READY_TIMEOUT_S);
    awaitReady(PRODUCT_URL, READY_TIMEOUT_S);

    const warmUpStartedAt = Date.now();
    startFlashSale(1);
    const propagationMs = awaitSoldOut(warmUpStartedAt);
    console.log(`propagation window (warm-up sale → first ${SOLD_OUT}): ${(propagationMs / 1000).toFixed(2)}s`);

    const sale = startFlashSale(QUANTITY);
    console.log(`flash sale started: product=${FLASH_PRODUCT} quantity=${sale.quantity} startsAt=${sale.startsAt} endsAt=${sale.endsAt}`);
    return { startsAt: sale.startsAt };
}

export function flash() {
    const res = placeFlashOrder('flash');
    if (res.status === 202) {
        accepted.add(1);
    } else if (isSoldOut(res)) {
        soldOut.add(1);
    } else {
        if (res.status === 429) {
            rateLimited.add(1);
        }
        unexpected.add(1, { status: String(res.status), code: errorCode(res) });
    }
    check(res, { 'accepted or sold out': (r) => r.status === 202 || isSoldOut(r) });
}

export function background() {
    const lines = randomProducts(randomInt(1, 3)).map((productId) => ({ productId, quantity: randomInt(1, 2) }));
    const res = placeOrder(lines, 'background', [202]);
    if (res.status === 429) {
        rateLimited.add(1);
    }
    check(res, { 'status 202': (r) => r.status === 202 });
}

export function teardown(data) {
    console.log(`report: load-tests/k6/report/flash-sale.sh (sale started at ${data.startsAt})`);
}
