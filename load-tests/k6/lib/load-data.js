// Yük verisinin k6 tarafı (seed/*.sql ile aynı formüller): müşteri id'leri ve yük ürünleri.

export const RICH_CUSTOMERS = 4500;
export const POOR_CUSTOMERS = 500;
export const CUSTOMERS = RICH_CUSTOMERS + POOR_CUSTOMERS;

export function customerId(n) {
    return `0198a1b2-1000-7000-8000-${String(n).padStart(12, '0')}`;
}

export const PRODUCTS = Array.from({ length: 10 }, (_, i) => `0198a1b2-0000-7000-8000-00000000${2001 + i}`);

export const FLASH_PRODUCT = '0198a1b2-0000-7000-8000-000000003001';

export function randomInt(min, max) {
    return min + Math.floor(Math.random() * (max - min + 1));
}

export function randomProducts(count) {
    const pool = PRODUCTS.slice();
    const picked = [];
    for (let i = 0; i < count; i++) {
        picked.push(pool.splice(randomInt(0, pool.length - 1), 1)[0]);
    }
    return picked;
}
