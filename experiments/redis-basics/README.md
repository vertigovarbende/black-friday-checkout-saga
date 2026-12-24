# redis-basics

Faz 4 deney uygulaması. Redis'in davranışını compose'daki Redis üzerinde görmek için yazıldı; servislerin mimari kurallarına (hexagonal, ArchUnit) uymaz. Servislerde Redis'e erişim bir port'un arkasındadır (`adapter.out.redis`, `docs/decisions/09-redis-kararlari.md`).

```bash
docker compose -f infra/docker/compose.yml --profile core up -d redis
mvn -pl experiments/redis-basics spring-boot:run
```

Uygulama `localhost:8200`'de açılır. İkinci bir instance için: `PORT=8201 mvn -pl experiments/redis-basics spring-boot:run`. Açılışta etkin Redis ayarları loglanır (`Redis client timeout=… connectTimeout=… disconnectedBehavior=…`).

`redis-cli` için:

```bash
redis() { MSYS_NO_PATHCONV=1 docker compose -f infra/docker/compose.yml exec redis redis-cli "$@"; }
```

Deneylerin key'leri `exp:` ile başlar. Redis'in kalıcılığı kapalı: yeniden başlayınca boş açılır.

| # | Deney | Paket |
|---|---|---|
| 7 | Atomiklik: `GET` + `SET`, `INCR`, `WATCH`, Lua; stok kapısı; uzun script | `atomic` |
| 8 | Redis yavaş ya da yok: istemci ne görür? | `resilience` |
| 9 | Rate limit: fixed window, sliding log, token bucket | `rate` |
| 10 | Distributed lock: `SET NX PX`, sahiplik, süresi dolan kilit, fencing token, eviction | `lock` |
| 11 | Pub/Sub: fire-and-forget, fan-out, yavaş abone | `pubsub` (adım 7) |
| 12 | Streams: consumer group, PEL, `XAUTOCLAIM`, dead stream | `streams` (adım 7) |

Kayıtlar `docs/experiments/`'te.
