package com.deveyk.orderflow.shared.redis.testsupport;

import org.junit.jupiter.api.AfterEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

// Compose'daki Redis'in aynısı: kalıcılık kapalı. Container bütün testlerde aynı; devre kesicinin durumu testler arasında
// taşınmasın diye context her testten sonra yeniden kurulur.
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public abstract class SharedRedisTestContainerConfiguration {

    private static final int REDIS_PORT = 6379;

    private static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:8.10"))
            .withExposedPorts(REDIS_PORT)
            .withCommand("redis-server", "--save", "", "--appendonly", "no");

    private static boolean paused;

    static {
        REDIS.start();
    }

    @DynamicPropertySource
    static void overrideProperties(final DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(REDIS_PORT));
    }

    // docker pause: süreç donar, bağlantı açık kalır, cevap gelmez (deney 8.2)
    protected static void pauseRedis() {
        REDIS.getDockerClient().pauseContainerCmd(REDIS.getContainerId()).exec();
        paused = true;
    }

    protected static void unpauseRedis() {
        if (!paused) {
            return;
        }
        REDIS.getDockerClient().unpauseContainerCmd(REDIS.getContainerId()).exec();
        paused = false;
    }

    @AfterEach
    void unpauseAfterTest() {
        unpauseRedis();
    }
}
