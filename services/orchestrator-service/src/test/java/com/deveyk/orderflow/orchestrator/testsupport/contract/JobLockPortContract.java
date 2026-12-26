package com.deveyk.orderflow.orchestrator.testsupport.contract;

import com.deveyk.orderflow.orchestrator.application.lock.model.JobLockOutcome;
import com.deveyk.orderflow.orchestrator.application.lock.model.JobLockResult;
import com.deveyk.orderflow.orchestrator.application.lock.port.JobLockPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// JobLockPort sözleşmesi (07 §12.1). Aynı testler bellekteki fake'e (Surefire) ve Redis adapter'ına (Failsafe) karşı
// koşar. "Kilidi başkası tutuyor" iç içe çağrıyla kurulur: iş çalışırken aynı görevi ikinci kez çalıştırmak.
public interface JobLockPortContract {

    Duration TTL = Duration.ofSeconds(30);

    JobLockPort jobLockPort();

    @Test
    @DisplayName("Kilit boşsa iş çalışır ve sonucu döner; iş bitince kilit bırakılır, sonraki çağrı da çalışır")
    default void givenFreeLock_whenRunTwice_thenBothRan() {
        // Given
        final String job = newJob();

        // When
        final JobLockResult<String> first = jobLockPort().runExclusively(job, TTL, () -> "first");
        final JobLockResult<String> second = jobLockPort().runExclusively(job, TTL, () -> "second");

        // Then
        assertThat(first).isEqualTo(JobLockResult.ran("first"));
        assertThat(second).isEqualTo(JobLockResult.ran("second"));
    }

    @Test
    @DisplayName("Kilit tutulurken aynı görev çalışmaz (SKIPPED, beklemeden); başka bir görev çalışır")
    default void givenLockHeld_whenRunSameAndOtherJob_thenSameSkippedOtherRan() {
        // Given
        final String job = newJob();
        final String otherJob = newJob();

        // When
        final JobLockResult<List<JobLockResult<String>>> outer = jobLockPort().runExclusively(job, TTL, () -> List.of(
                jobLockPort().runExclusively(job, TTL, () -> "inner"),
                jobLockPort().runExclusively(otherJob, TTL, () -> "other")));

        // Then
        assertThat(outer.outcome()).isEqualTo(JobLockOutcome.RAN);
        assertThat(outer.value()).containsExactly(JobLockResult.skipped(), JobLockResult.ran("other"));
    }

    @Test
    @DisplayName("İş exception fırlatırsa exception yukarı çıkar ve kilit yine bırakılır")
    default void givenFailingWork_whenRun_thenExceptionAndLockReleased() {
        // Given
        final String job = newJob();

        // When / Then
        assertThatThrownBy(() -> jobLockPort().runExclusively(job, TTL, () -> {
            throw new IllegalStateException("sweep failed");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jobLockPort().runExclusively(job, TTL, () -> "after")).isEqualTo(JobLockResult.ran("after"));
    }

    private static String newJob() {
        return "job-" + UUID.randomUUID();
    }
}
