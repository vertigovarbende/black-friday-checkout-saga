-- Ürünün flash sale tanımı (09 §6): üç kolon birlikte dolu ya da birlikte boş.
ALTER TABLE products ADD COLUMN flash_sale_quantity integer;
ALTER TABLE products ADD COLUMN flash_sale_starts_at timestamptz;
ALTER TABLE products ADD COLUMN flash_sale_ends_at timestamptz;

ALTER TABLE products ADD CONSTRAINT products_flash_sale_ck CHECK (
    (flash_sale_quantity IS NULL AND flash_sale_starts_at IS NULL AND flash_sale_ends_at IS NULL)
    OR (flash_sale_quantity > 0 AND flash_sale_ends_at > flash_sale_starts_at)
);
