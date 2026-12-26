package com.deveyk.orderflow.e2e.support;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

// Servislerin seed'leri: product-service R__seed_products.sql, payment-service'in seed cüzdanları.
// Compose'un verisi kalıcı olduğu için testler mutlak değere değil farka bakar.
public final class E2eTestData {

    private E2eTestData() {
    }

    // Cüzdanında 50.000 TRY var.
    public static final class Customer {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000000001");

        private Customer() {
        }
    }

    // Her çağrıda yeni müşteri: rate limit kovası dolu başlar. Cüzdanı yok: ödeme WALLET_NOT_FOUND ile reddedilir,
    // sipariş iptal edilir, stok bırakılır.
    public static final class NewCustomer {

        private NewCustomer() {
        }

        public static UUID next() {
            return UUID.randomUUID();
        }
    }

    // Cüzdanında 100 TRY var: Headphones'u alamaz.
    public static final class LowBalanceCustomer {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000000002");

        private LowBalanceCustomer() {
        }
    }

    public static final class Headphones {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000001001");
        public static final BigDecimal UNIT_PRICE = new BigDecimal("249.90");

        private Headphones() {
        }
    }

    // Sayılan flash sale testlerinin ürünü (FlashSaleGateIT, RedisRestartIT); başka test kullanmaz (satış sürerken
    // siparişleri kapıya takılırdı).
    public static final class Keyboard {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000001003");

        private Keyboard() {
        }
    }

    // Chaos'ta Redis donukken kapılı ürün (RedisDownIT); başka test kullanmaz.
    public static final class SmartTv {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000001002");

        private SmartTv() {
        }
    }

    // Ucuz ürün: mutlu yol, timeout ve iptal senaryoları her koşuda bir tane kullanır (seed'de 100 adet).
    public static final class UsbCable {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000001004");
        public static final BigDecimal UNIT_PRICE = new BigDecimal("89.90");

        private UsbCable() {
        }
    }

    // Az stoklu ürün (seed'de 5 adet): stok reddi.
    public static final class GameConsole {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000001005");

        private GameConsole() {
        }
    }

    // Seed'de yok: sipariş ORD_023 ile reddedilir, hiçbir şey oluşmaz (rate limit testi).
    public static final class UnknownProduct {

        public static final UUID ID = UUID.fromString("0198a1b2-0000-7000-8000-000000009999");

        private UnknownProduct() {
        }
    }

    // order-service: orderflow.rate-limit.capacity (10) ve refill-period (1 dk: 6 sn'de bir jeton). Redis yokken yerel kova
    // aynı ayarla çalışır.
    public static final class RateLimit {

        public static final int CAPACITY = 10;
        public static final int SECONDS_PER_TOKEN = 6;

        private RateLimit() {
        }
    }

    // infra/debezium/*.json
    public static final class Connectors {

        public static final String PAYMENT_OUTBOX = "payment-outbox";
        public static final String ORCHESTRATOR_OUTBOX = "orchestrator-outbox";
        public static final List<String> ALL = List.of("order-outbox", "product-outbox", PAYMENT_OUTBOX, ORCHESTRATOR_OUTBOX);

        private Connectors() {
        }
    }
}
