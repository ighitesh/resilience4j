# Retry wait changes

This note covers the retry changes only. They add no public API.

"Framework settings" below means `CommonRetryConfigurationProperties`, which Spring, Micronaut and Commons Configuration build on.

## 1. Negative wait durations are rejected

`RetryConfig.Builder.waitDuration` now rejects every negative duration.

```java
RetryConfig.custom().waitDuration(Duration.ofNanos(-1)); // now throws IllegalArgumentException
```

Before, durations between -1 ms and 0 passed the check, because `toMillis()` turned them into `0`. Zero and positive durations still pass.

## 2. The maximum wait applies without a multiplier

This is for exponential backoff **without** randomized wait. `exponentialMaxWaitDuration` was ignored if no multiplier was set. It now applies, with the default multiplier of 1.5.

With an initial wait of 1s and a maximum of 2s:

| Attempt | 1 | 2 | 3 | 6 |
|---|---:|---:|---:|---:|
| Before (ms) | 1000 | 1500 | 2250 | 7593 |
| After (ms) | 1000 | 1500 | 2000 | 2000 |

## 3. Jitter with exponential backoff

This applies when `enableExponentialBackoff` and `enableRandomizedWait` are both on.

- A supplied factor and maximum are used even if other optional settings are missing. The defaults are a multiplier of 1.5 and a factor of 0.5.
- With a maximum, the exponential wait is capped first and then randomized between `capped * (1 - factor)` and `min(max, capped * (1 + factor))`, in whole milliseconds, never above the maximum.
- A factor of `0` gives plain exponential backoff.

For example, with an initial wait of 1s, a multiplier of 2, a factor of 0.5 and a maximum of 2s, later waits fall between **1000 and 2000 ms**. Before, they were all exactly 2000 ms, so retries could bunch together.

Random-only mode is unchanged, and still does not use `exponentialMaxWaitDuration`.

## Base configs and the random factor

A base config's `randomizedWaitFactor` is not copied into child settings. This is existing behaviour. There is no inherit marker.

| Child config | Factor used |
|---|---|
| Sets `waitDuration` and a factor | The child's factor |
| Sets `waitDuration`, no factor | 0.5, not the base's factor |
| No `waitDuration` | The base's wait function is reused, with the base's factor. A factor set only on the child has no effect. |

A custom `intervalBiFunction` still replaces these backoff settings.

## Before you upgrade

- **Shorter waits:** capped exponential + random waits are often shorter than before.
- **Ignored settings now apply:** some factors and maximums that had no effect will change timing.
- **Earlier failures:** these now fail while the config is built:
  - a tiny negative `waitDuration` passed to the builder
  - exponential + random backoff with an initial wait or a maximum below 1 ms
  - non-random exponential backoff with a maximum below 1 ms and no multiplier

## Known gap

A `NaN` value is still accepted for the framework's random factor and multiplier. In capped exponential + random mode, a `NaN` factor gave 0 ms waits and a `NaN` multiplier gave 1 ms waits at attempt 3.
