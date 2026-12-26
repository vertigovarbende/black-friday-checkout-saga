import http from 'k6/http';
import { check, sleep } from 'k6';
import exec from 'k6/execution';
import { Counter } from 'k6/metrics';
import { CUSTOMERS, customerId, randomInt, randomProducts } from './lib/load-data.js';

// Black Friday (10 §2): ısınma → sıçrama → sürdürme → soğuma. Arrival-rate executor hızı cevap süresinden bağımsız
// tutar: yavaşlayan uygulama daha az istekle kendini saklayamaz, gecikme ve dropped_iterations olduğu gibi görünür.
// Hedef hız PEAK (istek/sn). Rate limit müşteri başına dakikada 10: CUSTOMERS >= 6 * PEAK olmalı (PEAK <= 830).
const PEAK = Number(__ENV.PEAK || 10);
const BASE_URL = __ENV.ORDER_SERVICE_URL || 'http://order-service:8081';
const READY_TIMEOUT_S = Number(__ENV.READY_TIMEOUT || 120);
const ORDERS = 'POST /api/v1/orders';

export const options = {
    scenarios: {
        black_friday: {
            executor: 'ramping-arrival-rate',
            startRate: Math.max(1, Math.ceil(PEAK / 10)),
            timeUnit: '1s',
            preAllocatedVUs: Math.max(10, PEAK),
            maxVUs: Math.max(50, PEAK * 4),
            stages: [
                { target: Math.max(1, Math.ceil(PEAK / 4)), duration: '30s' },  // ısınma
                { target: PEAK, duration: '1m' },                               // sıçrama
                { target: PEAK, duration: '1m' },                               // sürdürme
                { target: 0, duration: '30s' },                                 // soğuma
            ],
        },
    },
    // Eşikler sadece siparişlerde: setup()'ın hazırlık beklemesi sayılmaz.
    thresholds: {
        [`http_req_duration{name:${ORDERS}}`]: ['p(95)<500'],
        [`http_req_failed{name:${ORDERS}}`]: ['rate<0.01'],
    },
    summaryTrendStats: ['avg', 'med', 'p(95)', 'p(99)', 'max'],
    setupTimeout: `${READY_TIMEOUT_S + 30}s`,   // varsayılan 60 sn, hazırlık beklemesinden kısa
};

// Sipariş komut olarak kabul edilir: 202 başarı, gerisi http_req_failed'a sayılır.
http.setResponseCallback(http.expectedStatuses(202));

const rateLimited = new Counter('orderflow_rate_limited');

// Yük başlamadan order-service hazır olmalı: `up -d` servisleri yeniden oluşturduysa JVM'ler açılıyor olabilir.
export function setup() {
    for (let waited = 0; waited < READY_TIMEOUT_S; waited += 2) {
        const res = http.get(`${BASE_URL}/actuator/health/readiness`, {
            responseCallback: http.expectedStatuses(200),
            tags: { name: 'readiness' },
        });
        if (res.status === 200) {
            return;
        }
        sleep(2);
    }
    exec.test.abort(`order-service not ready after ${READY_TIMEOUT_S}s (${BASE_URL})`);
}

export default function () {
    const lines = randomProducts(randomInt(1, 3)).map((productId) => ({ productId, quantity: randomInt(1, 2) }));
    const res = http.post(`${BASE_URL}/api/v1/orders`, JSON.stringify({ lines }), {
        headers: {
            'Content-Type': 'application/json',
            'X-User-Id': customerId(randomInt(1, CUSTOMERS)),
        },
        tags: { name: ORDERS },
    });
    if (res.status === 429) {
        rateLimited.add(1);
    }
    check(res, { 'status 202': (r) => r.status === 202 });
}
