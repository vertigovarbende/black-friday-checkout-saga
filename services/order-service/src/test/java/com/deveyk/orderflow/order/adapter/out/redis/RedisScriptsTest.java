package com.deveyk.orderflow.order.adapter.out.redis;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

// Script dosyası yoksa ya da adı yanlışsa hata ilk Redis çağrısında çıkar (Spring script'i ilk kullanımda okur);
// bu test onu Redis'siz, build'de yakalar.
class RedisScriptsTest {

    static Stream<Named<String>> scripts() {
        return Stream.of(
                Named.of("rate limit token bucket", RedisRateLimitAdapter.TOKEN_BUCKET_SCRIPT),
                Named.of("stok kapısı, geçiş", RedisFlashSaleGateAdapter.TAKE_SCRIPT),
                Named.of("stok kapısı, kurulum", RedisFlashSaleGateAdapter.SEED_SCRIPT)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scripts")
    @DisplayName("Her Lua script'i classpath'te, boş değil ve SHA1'i hesaplanır")
    void givenScriptPath_whenLoad_thenPresentAndReadable(final String path) {
        // Given
        final ClassPathResource resource = new ClassPathResource(path);

        // When
        final RedisScript<Object> script = RedisScript.of(resource);

        // Then
        assertThat(resource.exists()).isTrue();
        assertThat(script.getScriptAsString()).isNotBlank();
        assertThat(script.getSha1()).hasSize(40);
    }
}
