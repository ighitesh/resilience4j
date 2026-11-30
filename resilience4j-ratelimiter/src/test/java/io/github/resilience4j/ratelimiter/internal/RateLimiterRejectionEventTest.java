package io.github.resilience4j.ratelimiter.internal;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.event.RateLimiterEvent;
import io.github.resilience4j.ratelimiter.event.RateLimiterOnFailureEvent;
import io.github.resilience4j.ratelimiter.event.RateLimiterOnFailureEvent.RejectionReason;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterRejectionEventTest {

    private static final Duration LONG_REFRESH = Duration.ofHours(1);

    private final List<RateLimiterEvent> events = new ArrayList<>();
    private SemaphoreBasedRateLimiter semaphoreLimiter;

    @AfterEach
    void tearDown() {
        Thread.interrupted();
        if (semaphoreLimiter != null) {
            semaphoreLimiter.shutdown();
        }
    }

    private static RateLimiterConfig config(Duration timeout) {
        return RateLimiterConfig.custom()
            .limitForPeriod(1)
            .limitRefreshPeriod(LONG_REFRESH)
            .timeoutDuration(timeout)
            .build();
    }

    private AtomicRateLimiter atomic(Duration timeout) {
        return listen(new AtomicRateLimiter("test", config(timeout)));
    }

    private SemaphoreBasedRateLimiter semaphore(Duration timeout) {
        semaphoreLimiter = new SemaphoreBasedRateLimiter("test", config(timeout));
        return listen(semaphoreLimiter);
    }

    private <T extends RateLimiter> T listen(T limiter) {
        limiter.getEventPublisher().onEvent(events::add);
        return limiter;
    }

    private void assertExistingBehaviour() {
        assertThat(events).hasSize(1);
        RateLimiterEvent event = events.get(0);
        assertThat(event).isExactlyInstanceOf(RateLimiterOnFailureEvent.class);
        assertThat(event.getEventType()).isEqualTo(RateLimiterEvent.Type.FAILED_ACQUIRE);
        assertThat(event.getRateLimiterName()).isEqualTo("test");
        assertThat(event.getNumberOfPermits()).isEqualTo(2);
        assertThat(event.getCreationTime()).isNotNull();
        assertThat(event.toString()).isEqualTo("RateLimiterEvent{type=FAILED_ACQUIRE, "
            + "rateLimiterName='test', creationTime=" + event.getCreationTime() + "}");
    }

    @Test
    void atomicAcquireRejectionKeepsExistingEventBehaviour() {
        assertThat(atomic(Duration.ZERO).acquirePermission(2)).isFalse();

        assertExistingBehaviour();
    }

    @Test
    void atomicReserveRejectionKeepsExistingEventBehaviour() {
        assertThat(atomic(Duration.ZERO).reservePermission(2)).isEqualTo(-1);

        assertExistingBehaviour();
    }

    @Test
    void atomicInterruptKeepsExistingEventBehaviour() {
        AtomicRateLimiter limiter = atomic(Duration.ofHours(3));
        Thread.currentThread().interrupt();

        assertThat(limiter.acquirePermission(2)).isFalse();

        assertThat(Thread.currentThread().isInterrupted()).isTrue();
        assertExistingBehaviour();
    }

    @Test
    void semaphoreRejectionKeepsExistingEventBehaviour() {
        assertThat(semaphore(Duration.ZERO).acquirePermission(2)).isFalse();

        assertExistingBehaviour();
    }

    @Test
    void semaphoreInterruptKeepsExistingEventBehaviour() {
        SemaphoreBasedRateLimiter limiter = semaphore(Duration.ofHours(3));
        Thread.currentThread().interrupt();

        assertThat(limiter.acquirePermission(2)).isFalse();

        assertThat(Thread.currentThread().isInterrupted()).isTrue();
        assertExistingBehaviour();
    }

    private void assertRejection(RejectionReason reason, Duration timeout) {
        assertThat(events).hasSize(1);
        RateLimiterOnFailureEvent event = (RateLimiterOnFailureEvent) events.get(0);
        assertThat(event.getRejectionReason()).isEqualTo(reason);
        assertThat(event.getTimeoutDuration()).isEqualTo(timeout);
    }

    @Test
    void existingConstructorsHaveNoRejectionContext() {
        for (RateLimiterOnFailureEvent event : new RateLimiterOnFailureEvent[]{
            new RateLimiterOnFailureEvent("test"), new RateLimiterOnFailureEvent("test", 2)}) {
            assertThat(event.getRejectionReason()).isNull();
            assertThat(event.getTimeoutDuration()).isNull();
        }
    }

    @Test
    void atomicAcquireReportsTimeout() {
        atomic(Duration.ofMillis(10)).acquirePermission(2);

        assertRejection(RejectionReason.TIMEOUT, Duration.ofMillis(10));
    }

    @Test
    void atomicReserveReportsTimeout() {
        atomic(Duration.ofMillis(10)).reservePermission(2);

        assertRejection(RejectionReason.TIMEOUT, Duration.ofMillis(10));
    }

    @Test
    void atomicReportsInterruptWhenWaitWasWithinTimeout() {
        AtomicRateLimiter limiter = atomic(Duration.ofHours(3));
        Thread.currentThread().interrupt();

        limiter.acquirePermission(2);

        assertRejection(RejectionReason.INTERRUPTED, Duration.ofHours(3));
    }

    @Test
    void atomicReportsTimeoutWhenWaitExceedsTimeoutEvenIfInterrupted() {
        AtomicRateLimiter limiter = atomic(Duration.ofMillis(10));
        Thread.currentThread().interrupt();

        limiter.acquirePermission(2);

        assertRejection(RejectionReason.TIMEOUT, Duration.ofMillis(10));
    }

    @Test
    void semaphoreReportsTimeout() {
        semaphore(Duration.ofMillis(10)).acquirePermission(2);

        assertRejection(RejectionReason.TIMEOUT, Duration.ofMillis(10));
    }

    @Test
    void semaphoreReportsInterrupt() {
        SemaphoreBasedRateLimiter limiter = semaphore(Duration.ofHours(3));
        Thread.currentThread().interrupt();

        limiter.acquirePermission(2);

        assertRejection(RejectionReason.INTERRUPTED, Duration.ofHours(3));
    }

    @Test
    void eventKeepsTimeoutThatAppliedAfterConfigChanges() {
        AtomicRateLimiter limiter = atomic(Duration.ZERO);
        limiter.reservePermission(2);

        limiter.changeTimeoutDuration(Duration.ofSeconds(1));

        assertRejection(RejectionReason.TIMEOUT, Duration.ZERO);
    }
}
