/*
 *
 *  Copyright 2016 Robert Winkler and Bohdan Storozhuk
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 *
 */
package io.github.resilience4j.ratelimiter.event;

import io.github.resilience4j.core.lang.Nullable;

import java.time.Duration;

public class RateLimiterOnFailureEvent extends AbstractRateLimiterEvent {

    @Nullable
    private final RejectionReason rejectionReason;
    @Nullable
    private final Duration timeoutDuration;

    public RateLimiterOnFailureEvent(String rateLimiterName) {
        this(rateLimiterName, 1);
    }

    public RateLimiterOnFailureEvent(String rateLimiterName, int numberOfPermits) {
        this(rateLimiterName, numberOfPermits, null, null);
    }

    public RateLimiterOnFailureEvent(String rateLimiterName, int numberOfPermits,
        @Nullable RejectionReason rejectionReason, @Nullable Duration timeoutDuration) {
        super(rateLimiterName, numberOfPermits);
        this.rejectionReason = rejectionReason;
        this.timeoutDuration = timeoutDuration;
    }

    @Override
    public Type getEventType() {
        return Type.FAILED_ACQUIRE;
    }

    /**
     * @return why the permission was rejected, or {@code null} if not known
     */
    @Nullable
    public RejectionReason getRejectionReason() {
        return rejectionReason;
    }

    /**
     * @return the timeout duration that applied to the rejected request, or {@code null} if not known
     */
    @Nullable
    public Duration getTimeoutDuration() {
        return timeoutDuration;
    }

    public enum RejectionReason {
        /** The permits could not be acquired within the timeout duration. */
        TIMEOUT,
        /** The thread was interrupted while acquiring the permits. */
        INTERRUPTED
    }
}
