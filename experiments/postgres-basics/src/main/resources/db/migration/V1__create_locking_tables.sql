-- Deney 13: product-service'in stoğunun sadeleştirilmiş hali. CHECK product-service'teki kural (products_stock_ck).
CREATE TABLE products
(
    id       uuid    PRIMARY KEY,
    on_hand  integer NOT NULL,
    reserved integer NOT NULL,
    version  bigint  NOT NULL,

    CONSTRAINT products_stock_ck CHECK (reserved >= 0 AND reserved <= on_hand)
);

-- Her başarılı rezervasyon bir satır: koşu sonunda reserved = satır sayısı olmalı (değilse güncelleme kayboldu).
CREATE TABLE reservations
(
    id         uuid        PRIMARY KEY,
    product_id uuid        NOT NULL,
    method     varchar(20) NOT NULL
);
