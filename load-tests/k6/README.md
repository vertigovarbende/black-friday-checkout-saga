# Yük testleri (k6)

Kararlar: `docs/decisions/10-yuk-ve-dayaniklilik-kararlari.md` §2. k6 compose'un `tools` profilinde, servislerle aynı Docker ağında çalışır; sonuçlar Prometheus'a remote write ile gider, Grafana'daki **orderflow → k6 Prometheus** dashboard'unda `testid` ile seçilir.

| Dosya | Ne |
|---|---|
| `black-friday.js` | Isınma 30 sn → sıçrama 1 dk → sürdürme 1 dk → soğuma 30 sn; hedef hız `PEAK` (istek/sn, varsayılan 10). Eşikler siparişlerde `p(95) < 500 ms`, `http_req_failed < %1`; başarı `202`. Yükten önce `setup()` order-service'in readiness'ini bekler (`READY_TIMEOUT`, varsayılan 120 sn), gelmezse koşuyu durdurur |
| `flash-sale.js` | Flash ürününde 5 sn'de `RATE`'e (istek/sn, varsayılan 50) sıçrama → 30 sn sürdürme → 5 sn soğuma, sipariş başına 1 adet; yanında saniyede `BG_RATE` (varsayılan 5) kapısız sipariş. `setup()` önce 1'lik bir satış açıp ilk `422 ORD_024`'ü bekler (satış order-service'e ulaştı; süre yayılma penceresi olarak yazılır), sonra asıl satışı (`QUANTITY`, varsayılan 100; `SALE_MINUTES`, varsayılan 5). Eşikler: kabul edilen ≤ `QUANTITY` (`orderflow_flash_accepted`), `http_req_failed < %1` (flash'ta başarı `202` ve `422`), kapısız siparişlerde `p(95) < 500 ms` |
| `lib/load-data.js` | Yük verisinin k6 tarafı: müşteri id'leri, yük ürünleri, flash ürünü (seed ile aynı formüller) |
| `lib/readiness.js` | `setup()`'ların hazırlık beklemesi (`READY_TIMEOUT`, varsayılan 120 sn) |
| `seed/` | Yük verisi: 5 000 cüzdan (4 500 zengin, 500'ü 50 TRY: siparişlerinin ~%10'u `PAYMENT_DECLINED`), iki DB'de 10 yük ürünü (2001–2010, stok 1 000 000) ve flash ürünü (3001, satışsız). `seed.sh` tekrar çalıştırılabilir |
| `report/` | Koşunun saga özeti: durum başına sayı ve uçtan uca süre (p50 / p95 / p99 / max), adım başına süre (komut → cevap), dakika başına süre (iş birikiyor mu), iptal sebepleri, servis başına Kafka retry'ları (kod başına WARN sayısı). `timeline.sh <orderId>`: tek siparişin servisler arası zaman çizelgesi (outbox → inbox yolculukları ve servislerin işi). `flash-sale.sh`: flash ürününün son satışı, satıştan beri siparişler ve rezervasyonlar (duruma göre), Redis'teki kapının değeri; fazla satışta çıkış kodu 1 |

## Bir koşu

Repo kökünden, Git Bash. `MSYS_NO_PATHCONV=1`: Git Bash `/scripts/…`'i Windows yoluna çevirmesin.

```bash
export MSYS_NO_PATHCONV=1

# 1. Sistem ayakta, örnekleme %10 (08 §13); connector'lar kayıtlı (setup/local-development.md §4.3).
#    Değişken değişince compose altı servisi yeniden oluşturur: hazır olmalarını bekle.
TRACING_SAMPLING=0.1 docker compose -f infra/docker/compose.yml --profile core --profile observability --profile apps up -d
for p in 8081 8082 8084 8085 8086 8087; do until curl -sf -o /dev/null http://localhost:$p/actuator/health/readiness; do sleep 2; done; done

# 2. Yük verisi (bir kez yeter; tekrar çalıştırmak güvenli)
load-tests/k6/seed/seed.sh

# 3. Koşu: başlangıç anı rapor için saklanır
start="$(date '+%Y-%m-%d %H:%M:%S%z')"
docker compose -f infra/docker/compose.yml --profile tools run --rm k6 run \
  -o experimental-prometheus-rw --tag testid=bf-10 -e PEAK=10 /scripts/black-friday.js

# 4. Veri doğru mu? Önce saga'ların durulmasını bekler
tools/consistency-checker/check.sh

# 5. Saga'ların uçtan uca süresi
load-tests/k6/report/report.sh "$start"
```

Koşudan sonra örneklemeyi geri almak için `TRACING_SAMPLING`'siz yeniden `up -d`.

## Flash sale koşusu

Adım 1 ve 2 aynı (seed flash ürününü de ekler). Satışı script açar; önceki koşunun satışı sürüyorsa yerine geçer.

```bash
docker compose -f infra/docker/compose.yml --profile tools run --rm k6 run \
  -o experimental-prometheus-rw --tag testid=fs-50 -e RATE=50 -e QUANTITY=100 /scripts/flash-sale.js

tools/consistency-checker/check.sh
load-tests/k6/report/flash-sale.sh
```

**Bakılacaklar:** k6'nın özetinde `orderflow_flash_accepted` (beklenen tam `QUANTITY`), `orderflow_flash_sold_out`, `202` ile `422`'nin süreleri ayrı (`http_req_duration{kind:flash,status:…}`), kapısız siparişlerin p95'i; `setup()`'ın yazdığı yayılma penceresi; raporda sipariş toplamı ≤ miktar ve kapı 0. Kapı geri saymaz: kabul edilip iptal edilen (`PAYMENT_DECLINED`) siparişler satışı eksik bırakır (09 §6).

**Koşu başına bakılacaklar:** k6'nın özeti (p95, p99, `http_req_failed`, `dropped_iterations`: hedef hızı tutturamadığı iterasyonlar, `orderflow_rate_limited`), Grafana'da Hikari (`hikaricp_connections_pending`, `hikaricp_connections_acquire_seconds`), consumer lag (`kafka_consumer_fetch_manager_records_lag_max`), DLT (`orderflow_messaging_dlt_total`), denetçinin sonucu ve `report.sh`'nin saga süreleri. Sonuçlar 10 §2'deki ölçüm tablosuna yazılır.

**Rate limit:** müşteri başına dakikada 10 (09 §5). 5 000 müşteriyle `PEAK` en fazla ~830 olabilir (`5000 ≥ 6 × PEAK`); aşılırsa `429`'lar `orderflow_rate_limited`'da görünür.

## Dashboard

`infra/observability/grafana/dashboards/k6-prometheus.json`: Grafana k6 bakımcılarının "k6 Prometheus" dashboard'u (grafana.com id 19665, kaynak `grafana/xk6-output-prometheus-remote`, lisansı AGPL-3.0). huseyinbabal/orderflow'daki kopyadan alındı; veri kaynağı bizim Prometheus'un uid'ine (`prometheus`) bağlandı, datasource değişkeni kaldırıldı.

## Notlar

- k6 2.4'te `experimental-prometheus-rw` deprecated (k6 3'te kalkacak, yerine `opentelemetry` çıkışı); imaj 2.4.0'da sabit, koşu başında bir uyarı yazar.
- Faz 7'de k6-operator ve `TestRun` (ROADMAP Faz 7 notu); script'ler aynen taşınır.
