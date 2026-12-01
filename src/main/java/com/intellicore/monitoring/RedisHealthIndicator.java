package com.intellicore.monitoring;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;

/**
 * Custom Redis HealthIndicator that performs a real Redis PING check.
 * When Redis is reachable, reports UP.
 * When Redis is unreachable or disabled, reports DEGRADED (rather than crashing
 * overall application readiness with 503) because RateLimiterService degrades
 * gracefully to an in-memory sliding window limiter.
 */
@Component("redisHealthIndicator")
@Slf4j
public class RedisHealthIndicator implements HealthIndicator {

    private final ObjectProvider<RedisConnectionFactory> connectionFactoryProvider;

    public RedisHealthIndicator(ObjectProvider<RedisConnectionFactory> connectionFactoryProvider) {
        this.connectionFactoryProvider = connectionFactoryProvider;
    }

    @Override
    public Health health() {
        RedisConnectionFactory factory = connectionFactoryProvider.getIfAvailable();
        if (factory == null) {
            return Health.status("DEGRADED")
                    .withDetail("mode", "in-memory-fallback")
                    .withDetail("reason", "RedisConnectionFactory is not configured")
                    .build();
        }

        try (RedisConnection connection = factory.getConnection()) {
            long start = System.currentTimeMillis();
            String pong = connection.ping();
            long latencyMs = System.currentTimeMillis() - start;
            return Health.up()
                    .withDetail("mode", "redis")
                    .withDetail("ping", pong != null ? pong : "PONG")
                    .withDetail("latencyMs", latencyMs)
                    .build();
        } catch (Exception ex) {
            log.debug("Redis health check degraded: {}", ex.getMessage());
            return Health.status("DEGRADED")
                    .withDetail("mode", "in-memory-fallback")
                    .withDetail("reason", ex.getMessage() != null ? ex.getMessage() : "Redis connection failed")
                    .build();
        }
    }
}
