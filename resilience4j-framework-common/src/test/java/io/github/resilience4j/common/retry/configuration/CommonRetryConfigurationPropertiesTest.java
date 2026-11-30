/*
 *
 * Copyright 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 *
 *
 */
package io.github.resilience4j.common.retry.configuration;

import io.github.resilience4j.common.CompositeCustomizer;
import io.github.resilience4j.retry.RetryConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

class CommonRetryConfigurationPropertiesTest {

    private static final Consumer<CommonRetryConfigurationProperties.InstanceProperties> WITH_WAIT_DURATION = instanceProperties -> instanceProperties.setWaitDuration(Duration.ofSeconds(1));
    private static final Consumer<CommonRetryConfigurationProperties.InstanceProperties> ENABLE_EXPONENTIAL_BACKOFF = instanceProperties -> instanceProperties.setEnableExponentialBackoff(true);
    private static final Consumer<CommonRetryConfigurationProperties.InstanceProperties> WITH_BACKOFF_MULTIPLIER = instanceProperties -> instanceProperties.setExponentialBackoffMultiplier(2.0);
    private static final Consumer<CommonRetryConfigurationProperties.InstanceProperties> WITH_EXPONENTIAL_MAX_WAIT_DURATION = instanceProperties -> instanceProperties.setExponentialMaxWaitDuration(Duration.ofSeconds(5));
    private static final Consumer<CommonRetryConfigurationProperties.InstanceProperties> ENABLE_RANDOMIZED_WAIT = instanceProperties -> instanceProperties.setEnableRandomizedWait(true);
    private static final Consumer<CommonRetryConfigurationProperties.InstanceProperties> WITH_RANDOMIZED_FACTOR = instanceProperties -> instanceProperties.setRandomizedWaitFactor(0.5);

    @Test
    void createRetryConfig_withDefault() {
        testCreateRetryConfig();
    }

    @Test
    void createRetryConfig_withWaitDuration() {
        testCreateRetryConfig(WITH_WAIT_DURATION);
    }

    @Test
    void createRetryConfig_withExponentialBackoff() {
        testCreateRetryConfig(WITH_WAIT_DURATION, ENABLE_EXPONENTIAL_BACKOFF);
    }

    @Test
    void createRetryConfig_withBackoffMultiplier() {
        testCreateRetryConfig(WITH_WAIT_DURATION, ENABLE_EXPONENTIAL_BACKOFF, WITH_BACKOFF_MULTIPLIER);
    }

    @Test
    void createRetryConfig_withExponentialMaxWaitDuration() {
        testCreateRetryConfig(WITH_WAIT_DURATION, ENABLE_EXPONENTIAL_BACKOFF, WITH_BACKOFF_MULTIPLIER, WITH_EXPONENTIAL_MAX_WAIT_DURATION);
    }

    @Test
    void createRetryConfig_withRandomizedWait() {
        testCreateRetryConfig(WITH_WAIT_DURATION, ENABLE_RANDOMIZED_WAIT);
    }

    @Test
    void createRetryConfig_withRandomizedFactor() {
        testCreateRetryConfig(WITH_WAIT_DURATION, ENABLE_RANDOMIZED_WAIT, WITH_RANDOMIZED_FACTOR);
    }

    @Test
    void createRetryConfig_withRandomizedExponentialBackoff() {
        testCreateRetryConfig(WITH_WAIT_DURATION, ENABLE_RANDOMIZED_WAIT, ENABLE_EXPONENTIAL_BACKOFF);
    }

    @Test
    void createRetryConfig_withRandomizedExponentialBackoffMultiplier() {
        testCreateRetryConfig(WITH_WAIT_DURATION, ENABLE_RANDOMIZED_WAIT, ENABLE_EXPONENTIAL_BACKOFF, WITH_BACKOFF_MULTIPLIER);
    }

    @Test
    void createRetryConfig_withRandomizedFactorExponentialBackoffMultiplier() {
        testCreateRetryConfig(WITH_WAIT_DURATION, ENABLE_RANDOMIZED_WAIT, WITH_RANDOMIZED_FACTOR, ENABLE_EXPONENTIAL_BACKOFF, WITH_BACKOFF_MULTIPLIER);
    }

    @Test
    void createRetryConfig_withRandomizedExponentialMaxWaitDuration() {
        testCreateRetryConfig(WITH_WAIT_DURATION, ENABLE_RANDOMIZED_WAIT, WITH_RANDOMIZED_FACTOR, ENABLE_EXPONENTIAL_BACKOFF, WITH_BACKOFF_MULTIPLIER, WITH_EXPONENTIAL_MAX_WAIT_DURATION);
    }

    @Test
    void exponentialMaxWaitDurationShouldCapWaitWithoutBackoffMultiplier() {
        CommonRetryConfigurationProperties.InstanceProperties instanceProperties = new CommonRetryConfigurationProperties.InstanceProperties()
            .setWaitDuration(Duration.ofSeconds(1))
            .setEnableExponentialBackoff(true)
            .setExponentialMaxWaitDuration(Duration.ofSeconds(2));
        CommonRetryConfigurationProperties properties = new CommonRetryConfigurationProperties();
        properties.getInstances().put("test", instanceProperties);

        RetryConfig retryConfig = properties.createRetryConfig("test", new CompositeCustomizer<>(List.of()));

        assertThat(retryConfig.getIntervalBiFunction().apply(6, null)).isEqualTo(2000L);
    }

    @Test
    void jitteredWaitShouldSpreadBelowMaxOnceCapped() {
        assertThat(CommonRetryConfigurationProperties.jitteredWait(32_000, 0.5, 2_000, 0.0)).isEqualTo(1_000);
        assertThat(CommonRetryConfigurationProperties.jitteredWait(32_000, 0.5, 2_000, 0.5)).isEqualTo(1_500);
        assertThat(CommonRetryConfigurationProperties.jitteredWait(32_000, 0.5, 2_000, 0.999999)).isEqualTo(2_000);
    }

    @Test
    void jitteredWaitShouldSpreadBothWaysWellBelowMax() {
        assertThat(CommonRetryConfigurationProperties.jitteredWait(1_000, 0.5, 5_000, 0.0)).isEqualTo(500);
        assertThat(CommonRetryConfigurationProperties.jitteredWait(1_000, 0.5, 5_000, 0.999999)).isEqualTo(1_500);
    }

    @Test
    void jitteredWaitShouldBeExactWithZeroFactor() {
        assertThat(CommonRetryConfigurationProperties.jitteredWait(3_000, 0.0, 3_000, 0.999999)).isEqualTo(3_000);
    }

    @Test
    void jitteredWaitShouldNeverExceedMaxWhenRounding() {
        // unclipped window 1.5..4.5, clipped to 1.5..4: inclusive rounding must stop at the maximum
        assertThat(CommonRetryConfigurationProperties.jitteredWait(3, 0.5, 4, 0.999999)).isEqualTo(4);
    }

    @Test
    void jitteredWaitShouldNeverExceedMaxAtLargestRandomSample() {
        // floating-point addition rounds low + sample * width up to max + 1
        assertThat(CommonRetryConfigurationProperties.jitteredWait(1, 0.0, 1, Math.nextDown(1.0))).isEqualTo(1);
        assertThat(CommonRetryConfigurationProperties.jitteredWait(32_000, 0.0, 2_000, Math.nextDown(1.0))).isEqualTo(2_000);
    }

    @Test
    void jitteredWaitShouldNeverBeZero() {
        assertThat(CommonRetryConfigurationProperties.jitteredWait(1, 0.5, 1, 0.0)).isEqualTo(1);
    }

    @Test
    void randomizedBackoffShouldKeepJitterAtMaxWait() {
        assertSpread(randomizedBackoff(1000, 2000L, 2.0, 0.5), 6, 1000, 2000);
    }

    @Test
    void randomizedBackoffShouldCapWithoutMultiplier() {
        RetryConfig retryConfig = randomizedBackoff(1000, 2000L, null, 0.0);

        assertThat(waits(retryConfig, 1, 2, 3, 6)).containsExactly(1000L, 1500L, 2000L, 2000L);
    }

    @Test
    void randomizedBackoffShouldCapWithoutFactor() {
        assertSpread(randomizedBackoff(1000, 2000L, 2.0, null), 6, 1000, 2000);
    }

    @Test
    void randomizedBackoffShouldCapWithOnlyMaxWait() {
        assertSpread(randomizedBackoff(1000, 2000L, null, null), 6, 1000, 2000);
    }

    @Test
    void randomizedBackoffShouldStayInWindowAtHighAttempt() {
        assertThat(samples(randomizedBackoff(1000, 2000L, 2.0, 0.5), 100))
            .allSatisfy(wait -> assertThat(wait).isBetween(1000L, 2000L));
    }

    @Test
    void randomizedBackoffShouldSpreadBelowMaxSmallerThanInitialWait() {
        assertSpread(randomizedBackoff(1000, 500L, 2.0, 0.5), 1, 250, 500);
    }

    @Test
    void randomizedBackoffShouldRejectInvalidInitialWaitAtBuild() {
        assertThatThrownBy(() -> randomizedBackoff(0, 2000L, 2.0, 0.5))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void randomizedBackoffShouldRejectZeroMaxWaitAtBuild() {
        assertThatThrownBy(() -> randomizedBackoff(1000, 0L, null, null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void randomizedBackoffShouldNotCopyBaseFactorIntoChild() {
        CommonRetryConfigurationProperties properties = new CommonRetryConfigurationProperties();
        properties.getConfigs().put("base", new CommonRetryConfigurationProperties.InstanceProperties()
            .setWaitDuration(Duration.ofSeconds(1))
            .setEnableExponentialBackoff(true)
            .setEnableRandomizedWait(true)
            .setExponentialBackoffMultiplier(2.0)
            .setExponentialMaxWaitDuration(Duration.ofSeconds(2))
            .setRandomizedWaitFactor(0.0));
        CommonRetryConfigurationProperties.InstanceProperties child = new CommonRetryConfigurationProperties.InstanceProperties()
            .setBaseConfig("base")
            .setWaitDuration(Duration.ofSeconds(1));
        properties.getInstances().put("child", child);

        RetryConfig retryConfig = properties.createRetryConfig("child", new CompositeCustomizer<>(List.of()));

        assertThat(child.getRandomizedWaitFactor()).isNull();
        assertThat(samples(retryConfig, 1))
            .allSatisfy(wait -> assertThat(wait).isBetween(500L, 1500L))
            .anySatisfy(wait -> assertThat(wait).isNotEqualTo(1000L));
    }

    @Test
    void randomizedBackoffShouldUseFactorWithoutMultiplier() {
        RetryConfig retryConfig = randomizedBackoff(1000, null, null, 0.0);

        assertThat(waits(retryConfig, 1, 2, 3)).containsExactly(1000L, 1500L, 2250L);
    }

    @Test
    void randomizedBackoffShouldKeepDefaultSpreadWithoutOptionalSettings() {
        assertThat(samples(randomizedBackoff(1000, null, null, null), 1))
            .allSatisfy(wait -> assertThat(wait).isBetween(500L, 1500L));
    }

    @Test
    void randomizedBackoffShouldRejectInvalidInitialWaitWithoutMaxAtBuild() {
        assertThatThrownBy(() -> randomizedBackoff(0, null, null, 0.0))
            .isInstanceOf(IllegalArgumentException.class);
    }

    private static RetryConfig randomizedBackoff(long waitMillis, Long maxMillis, Double multiplier, Double factor) {
        CommonRetryConfigurationProperties.InstanceProperties instanceProperties = new CommonRetryConfigurationProperties.InstanceProperties()
            .setWaitDuration(Duration.ofMillis(waitMillis))
            .setEnableExponentialBackoff(true)
            .setEnableRandomizedWait(true);
        if (maxMillis != null) {
            instanceProperties.setExponentialMaxWaitDuration(Duration.ofMillis(maxMillis));
        }
        if (multiplier != null) {
            instanceProperties.setExponentialBackoffMultiplier(multiplier);
        }
        if (factor != null) {
            instanceProperties.setRandomizedWaitFactor(factor);
        }
        CommonRetryConfigurationProperties properties = new CommonRetryConfigurationProperties();
        properties.getInstances().put("test", instanceProperties);
        return properties.createRetryConfig("test", new CompositeCustomizer<>(List.of()));
    }

    private static List<Long> waits(RetryConfig retryConfig, int... attempts) {
        return Arrays.stream(attempts)
            .mapToObj(attempt -> retryConfig.<Object>getIntervalBiFunction().apply(attempt, null))
            .toList();
    }

    private static List<Long> samples(RetryConfig retryConfig, int attempt) {
        return Stream.generate(() -> retryConfig.<Object>getIntervalBiFunction().apply(attempt, null))
            .limit(200)
            .toList();
    }

    private static void assertSpread(RetryConfig retryConfig, int attempt, long min, long max) {
        assertThat(samples(retryConfig, attempt))
            .allSatisfy(wait -> assertThat(wait).isBetween(min, max))
            .anySatisfy(wait -> assertThat(wait).isLessThan(max));
    }

    @SafeVarargs
    private void testCreateRetryConfig(Consumer<CommonRetryConfigurationProperties.InstanceProperties>... customizers) {
        String defaultConfigurationName = "default";
        String testConfigurationName = "test";

        CommonRetryConfigurationProperties properties = new CommonRetryConfigurationProperties();
        properties.getConfigs().put(defaultConfigurationName, new CommonRetryConfigurationProperties.InstanceProperties().setWaitDuration(Duration.ofSeconds(1)));

        CommonRetryConfigurationProperties.InstanceProperties instanceProperties = new CommonRetryConfigurationProperties.InstanceProperties().setBaseConfig(defaultConfigurationName);
        Arrays.stream(customizers).forEachOrdered(customizer -> customizer.accept(instanceProperties));
        properties.getInstances().put(testConfigurationName, instanceProperties);

        RetryConfig retryConfig = properties.createRetryConfig(testConfigurationName, new CompositeCustomizer<>(List.of()));

        assertThat(retryConfig).isNotNull(); // assert that retryConfig does not throw an exception
        assertThat(retryConfig.getIntervalFunction()).isNull();
        assertThat(retryConfig.getIntervalBiFunction()).isNotNull();
    }

}