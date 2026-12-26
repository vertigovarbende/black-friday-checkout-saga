/**
 * feed-service · adapter.out
 *
 * Port'ların implementasyonları; adapter'lar package-private'tır.
 *
 * redis: stream (Redis Streams: yazma, okuma, geri verme, dead stream), pubsub (canlı kanal: yayın ve abonelik),
 * support (Lettuce bağlantıları, hata cevabı, metrik etiketi). Bağımlılık tek yönde: pubsub → stream → support;
 * alt paketler arası kullanılan mapper ve yardımcılar public. adapter.in'e bağımlı olamaz.
 *
 * Ayrıntı: docs/decisions/01-paket-yapisi-kararlari.md §4
 */
package com.deveyk.orderflow.feed.adapter.out;
