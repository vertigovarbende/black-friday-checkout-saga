package com.deveyk.orderflow.e2e.support;

import org.awaitility.Awaitility;
import org.awaitility.core.ConditionTimeoutException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public final class DockerControl {

    private static final Duration COMMAND_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration READY_TIMEOUT = Duration.ofSeconds(30);
    private static final String PONG = "PONG";

    private final String redisContainer;

    public DockerControl(final String redisContainer) {
        this.redisContainer = redisContainer;
    }

    public void pauseRedis() {
        docker("pause", redisContainer);
    }

    public void unpauseRedis() {
        docker("unpause", redisContainer);
        awaitRedisReady();
    }

    public void restartRedis() {
        docker("restart", redisContainer);
        awaitRedisReady();
    }

    public void awaitRedisReady() {
        try {
            Awaitility.await("redis container %s answers PING".formatted(redisContainer))
                    .atMost(READY_TIMEOUT)
                    .pollInterval(Duration.ofMillis(500))
                    .until(this::redisAnswers);
        } catch (final ConditionTimeoutException e) {
            throw new AssertionError("Redis container %s does not answer PING. If a chaos test was interrupted: docker unpause %s"
                    .formatted(redisContainer, redisContainer), e);
        }
    }

    public long redisChannelSubscribers(final String channel) {
        final String output = docker("exec", redisContainer, "redis-cli", "PUBSUB", "NUMSUB", channel);
        return Long.parseLong(output.lines().toList().getLast().strip());
    }

    private boolean redisAnswers() {
        final CommandResult result = run(List.of("docker", "exec", redisContainer, "redis-cli", "PING"));
        return result.exitCode() == 0 && PONG.equals(result.output());
    }

    private String docker(final String... arguments) {

        final List<String> command = new ArrayList<>();
        command.add("docker");
        command.addAll(List.of(arguments));

        final CommandResult result = run(command);

        if (result.exitCode() != 0) {
            throw new AssertionError("%s failed (%d): %s".formatted(String.join(" ", command), result.exitCode(), result.output()));
        }

        return result.output();
    }

    private static CommandResult run(final List<String> command) {

        final Process process;
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
        } catch (final IOException e) {
            throw new AssertionError("docker CLI is not available: %s".formatted(e.getMessage()), e);
        }

        try {

            if (!process.waitFor(COMMAND_TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new AssertionError("%s did not finish in %s".formatted(String.join(" ", command), COMMAND_TIMEOUT));
            }

            final String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            return new CommandResult(process.exitValue(), output);

        } catch (final IOException e) {
            throw new AssertionError("output of %s is not readable".formatted(String.join(" ", command)), e);
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private record CommandResult(int exitCode, String output) {
    }
}
