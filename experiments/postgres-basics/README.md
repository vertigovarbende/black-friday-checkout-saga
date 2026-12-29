# postgres-basics

Faz 5 deney uygulaması. Postgres'in eşzamanlılık davranışını compose'daki primary üzerinde görmek için yazıldı; servislerin mimari kurallarına (hexagonal, ArchUnit) uymaz. Tablolar `postgres` veritabanının `exp` şemasında (Flyway açılışta kurar); servislerin veritabanlarına dokunulmaz.

```bash
docker compose -f infra/docker/compose.yml --profile core up -d postgres-primary
mvn -pl experiments/postgres-basics spring-boot:run
```

Uygulama `localhost:8300`'de açılır. Havuz servislerdeki gibi 10 bağlantı; değiştirmek için `POOL_SIZE=…`, bağlantı bekleme süresi `POOL_TIMEOUT_MS=…` (varsayılan 30 000):

```bash
POOL_SIZE=10 POOL_TIMEOUT_MS=2000 mvn -pl experiments/postgres-basics spring-boot:run
```

| # | Deney | Paket |
|---|---|---|
| 13 | Kilitleme: naive, optimistic, pessimistic, koşullu `UPDATE`; bellekte stok kapısı | `locking` |

## Deney 13

`POST /locking/run`: ürünleri sıfırdan kurar, `requests` isteği `threads` thread'e dağıtır (her istek rastgele bir üründen 1 adet ayırır), sonucu JSON döner.

| Parametre | Varsayılan | Ne |
|---|---|---|
| `method` | (zorunlu) | `naive`, `optimistic`, `pessimistic`, `conditional` |
| `threads` | 16 | Eşzamanlı istek sayısı |
| `requests` | 1000 | Toplam istek |
| `stock` | 500 | Ürün başına stok |
| `products` | 1 | Ürün sayısı (1 = tek sıcak ürün) |
| `maxRetries` | 3 | `optimistic`'te çakışınca en fazla tekrar; sonra vazgeçer (`gaveUp`) |
| `holdMs` | 0 | Kilit (ya da okuma) ile commit arasındaki ek iş (product-service'te aynı transaction'daki inbox / outbox yazmaları) |
| `gate` | false | Veritabanından önce bellekte ürün başına sayaç (Redis kapısının ön filtresi, ağsız); tükenince `gated` |

```bash
curl -s -X POST 'localhost:8300/locking/run?method=optimistic&threads=32&requests=2000&stock=500'
```

Cevap: süre ve throughput; sonuçlar (`sold`, `sold_out`, `gave_up`, `gated`, `error`) ve hatalar (en içteki exception'ın adı); tekrarlar (toplam, istek başına en fazla); istek başına gecikme (p50 / p95 / p99 / max, ms); havuz (boyut, timeout, bağlantı bekleyen thread'lerin ve kullanılan bağlantıların en yükseği, 10 ms'de bir); son durum (`reserved`, `reservations` = başarılı rezervasyon satırları, `lostUpdates` = `reservations − reserved`, `oversold` = stoğu aşan rezervasyon).

Kayıt: `docs/experiments/13-locking.md`.
