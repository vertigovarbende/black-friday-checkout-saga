/**
 * shared-redis: servislerin ortak Redis altyapısı. Kısa komut ve bağlantı timeout'ları
 * (RedisDefaultsEnvironmentPostProcessor), kopukken komutları reddetme ve kısa yeniden bağlanma beklemesi
 * (SharedRedisAutoConfiguration), devre kesici (RedisCircuitBreaker) ve adapter'ların kullandığı RedisGuard.
 * Lua script'leri kullanımlarında kalır (01 §3.3 kural 2). Spring Boot starter.
 *
 * Ayrıntı: docs/decisions/09-redis-kararlari.md §2, docs/experiments/08-redis-down.md.
 */
package com.deveyk.orderflow.shared.redis;
