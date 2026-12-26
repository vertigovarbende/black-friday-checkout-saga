# Tutarlılık denetçisi

Yük ya da chaos koşusundan sonra servis DB'lerindeki değişmezleri kontrol eder (`docs/decisions/10-yuk-ve-dayaniklilik-kararlari.md` §3). k6'nın eşikleri "sistem cevap verdi mi?", denetçi "veri doğru mu?" sorusunu cevaplar.

## Çalıştırma

Compose `core` ayaktayken, repo kökünden (Git Bash):

```bash
tools/consistency-checker/check.sh
```

Sorgular `docker exec orderflow-postgres-primary-1 psql` ile primary'de çalışır; `psql` kurulumu ve ayrı bir DB kullanıcısı gerekmez. Çıkış kodu `0` bütün kurallar tutuyor, `1` en az bir kural bozuk, `2` çalıştırılamadı (container yok, sorgu hatası).

Önce yoldaki saga'ları bekler (deadline'ı olan `RUNNING` / `COMPENSATING`; 5 sn'de bir, en fazla `SETTLE_TIMEOUT`), sonra `order.completed` ile kesinleşen rezervasyonlar için `SETTLE_GRACE` kadar daha. Süre dolarsa yine kontrol eder; bitmeyen saga'lar K3'te görünür.

| Değişken | Varsayılan | Ne |
|---|---|---|
| `PG_CONTAINER` | `orderflow-postgres-primary-1` | Primary'nin container adı |
| `SETTLE_TIMEOUT` | `180` | Yoldaki saga'lar için en fazla bekleme (sn) |
| `SETTLE_GRACE` | `10` | Saga'lar bittikten sonra ek bekleme (sn) |
| `DEADLINE_GRACE` | `1 minute` | K3: deadline'ı bu kadar geçmiş saga takılmış sayılır |
| `PENDING_MAX_AGE` | `5 minutes` | K4: bundan eski `PENDING` sipariş takılmış sayılır |
| `SAMPLE` | `5` | Bozuk kural başına gösterilen satır |

## Kurallar

| # | DB | Kural |
|---|---|---|
| K1 | product | Her üründe `reserved` = `RESERVED` rezervasyon satırlarının toplamı (`0 ≤ reserved ≤ on_hand` zaten CHECK'te) |
| K2 | payment | Her cüzdanda `held` = müşterinin `AUTHORIZED` ödemelerinin toplamı (`0 ≤ held ≤ balance` zaten CHECK'te) |
| K3 | orchestrator | Takılmış (deneme sınırında deadline'ı NULL'a çekilmiş) ya da deadline'ı `DEADLINE_GRACE`'ten fazla geçmiş `RUNNING` / `COMPENSATING` saga yok |
| K4 | order | `PENDING_MAX_AGE`'den eski `PENDING` sipariş yok (saga'sı hiç başlamamış siparişler de) |
| S1a–c | hepsi | `COMPLETED` saga ⇔ `COMPLETED` sipariş ⇔ `CAPTURED` ödeme ⇔ `COMMITTED` rezervasyon |
| S2a | orchestrator, order | `CANCELLED` saga ⇔ `CANCELLED` sipariş |
| S2b | orchestrator, payment | Bitmiş saga'nın `AUTHORIZED` ödemesi kalmamış |
| S2c | orchestrator, product | Bitmiş saga'nın `RESERVED` rezervasyonu kalmamış |

Servisler arası kurallarda DB'ler ayrı olduğu için join yok: her DB'den `orderId` listesi okunur (saga'daki her aggregate'in id'si `orderId`), script `comm` ile karşılaştırır. `VOIDED` / `DECLINED` ödemeler, `RELEASED` / `REJECTED` rezervasyonlar ve kapanış kayıtları (`checkout-saga.md` §6) iptal edilen siparişte beklenen sonuç olduğu için listelenmez.

Çıktıda bozuk kural başına satırlar: K1 `ürün reserved hesaplanan`, K2 `cüzdan held hesaplanan`, K3 `saga durum adım deadline|stuck`, K4 `sipariş placed_at`, S1 / S2a `id only <taraf>`, S2b / S2c `id`.

## Notlar

- Kurallar DB'deki bütün veriye bakar; önceki fazlardan kalan tutarsız veri (ör. saga'dan önceki Faz 2 siparişleri `PENDING`) K4'te görünür. Temiz başlangıç: `docker compose -f infra/docker/compose.yml down -v`.
- Yük sırasında değil, sonra koşar: yolda saga varken S1 ve S2 geçici olarak tutmaz.
