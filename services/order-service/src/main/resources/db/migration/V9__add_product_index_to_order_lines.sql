-- Stok kapısı yeniden kurulurken satış başladığından beri bir ürünün kaç adet sipariş edildiği sayılır (09 §6).
CREATE INDEX order_lines_product_id_ix ON order_lines (product_id);
