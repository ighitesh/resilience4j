# Rate limiter rejection event changes

`RateLimiterOnFailureEvent` now says **why** a request was rejected and **which timeout applied**.

## New API

| Addition | Meaning |
|---|---|
| `getRejectionReason()` | `TIMEOUT`, `INTERRUPTED`, or `null` if not known |
| `getTimeoutDuration()` | The timeout that applied to the rejected request, or `null` if not known |
| `RejectionReason` | A new enum nested in the event class |
| Four-argument constructor | Takes the name, permits, reason and timeout |

Both limiters supply both values. Events created with the two older constructors return `null` for both.

## Usage

```java
rateLimiter.getEventPublisher()
    .onFailure(event -> log.warn("Rejected by {}: reason={}, timeout={}, permits={}",
        event.getRateLimiterName(), event.getRejectionReason(),
        event.getTimeoutDuration(), event.getNumberOfPermits()));
```

An `onEvent` listener receives the general `RateLimiterEvent` type. Check for `RateLimiterOnFailureEvent` before reading the new values.

## When each reason is reported

| Limiter and path | Situation | Reason |
|---|---|---|
| `AtomicRateLimiter.acquirePermission` | The required wait is longer than the timeout, even if the thread is also interrupted | `TIMEOUT` |
| `AtomicRateLimiter.acquirePermission` | The wait fits within the timeout, but the thread is interrupted | `INTERRUPTED` |
| `AtomicRateLimiter.reservePermission` | The required wait is longer than the timeout | `TIMEOUT` |
| `SemaphoreBasedRateLimiter.acquirePermission` | No permits within the timeout, including a zero timeout | `TIMEOUT` |
| `SemaphoreBasedRateLimiter.acquirePermission` | The thread is interrupted | `INTERRUPTED` |

- **Timeout value:** it is the timeout used for that request. Changing the limiter's configuration later doesn't change an event. It is not the time spent waiting, or a "retry after" value.
- **Interrupts:** the failure event is still published when the `RateLimiter.waitForPermission` helper then throws `AcquirePermissionCancelledException` instead of `RequestNotPermitted`.

## What stays the same

- Both older constructors and the `RateLimiterEvent` interface.
- The event type (`FAILED_ACQUIRE`), limiter name, permit count, creation time and `toString()` output. `toString()` doesn't include the new values.
- Rejection results and success events.
- Events are published only when at least one listener is registered.

## Not included

The `ratelimiterevents` actuator endpoint doesn't return the new values, because `RateLimiterEventDTO` is unchanged.

## Tests

`RateLimiterRejectionEventTest` covers the new values and the existing event behaviour for both limiters.
