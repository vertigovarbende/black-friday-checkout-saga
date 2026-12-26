// Yük verisinin k6 tarafı (seed/*.sql ile aynı formüller): müşteri id'leri ve yük ürünleri.

// 0198a1b2-1000-7000-8000-<12 haneli sıra>; servislerin seed'indeki -0000- aralığıyla çakışmaz.
export const RICH_CUSTOMERS = 4500;     // 1..4500: bakiye 10 000 000 TRY, siparişleri tamamlanır
export const POOR_CUSTOMERS = 500;      // 4501..5000: bakiye 50 TRY, siparişleri PAYMENT_DECLINED ile iptal edilir
export const CUSTOMERS = RICH_CUSTOMERS + POOR_CUSTOMERS;

export function customerId(n) {
    return `0198a1b2-1000-7000-8000-${String(n).padStart(12, '0')}`;
}

// Yük ürünleri 2001..2010: iki DB'de de aynı id ve fiyatla, stok 1 000 000.
export const PRODUCTS = Array.from({ length: 10 }, (_, i) => `0198a1b2-0000-7000-8000-00000000${2001 + i}`);

export function randomInt(min, max) {
    return min + Math.floor(Math.random() * (max - min + 1));
}

// count kadar farklı ürün: aynı ürün iki satırda olamaz (DUPLICATE_PRODUCT_LINE).
export function randomProducts(count) {
    const pool = PRODUCTS.slice();
    const picked = [];
    for (let i = 0; i < count; i++) {
        picked.push(pool.splice(randomInt(0, pool.length - 1), 1)[0]);
    }
    return picked;
}
