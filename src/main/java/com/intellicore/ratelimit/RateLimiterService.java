package com.intellicore.ratelimit;

import com.intellicore.exception.RateLimitExceededException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Redis-backed rate limiter with automatic in-memory fallback.
 *
 * Uses a 60-second window counter per key (API + API key / user / IP).
 * When Redis is unavailable, automatically falls back to a thread-safe
 * in-memory counter so rate limiting continues to protect the gateway
 * without crashing requests.
 */
@Service
@Slf4j
public class RateLimiterService {

    private final RedisTemplate<String, String> redisTemplate;
    private final int defaultRpm;

    private final Map<String, WindowCounter> fallbackCounters = new ConcurrentHashMap<>();
    private volatile boolean redisLastCheckHealthy = true;

    public RateLimiterService(
            ObjectProvider<RedisTemplate<String, String>> redisTemplateProvider,
            @Value("${app.rate-limit.requests-per-minute:60}") int defaultRpm) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
        this.defaultRpm = defaultRpm;
    }

    public RateLimitDecision evaluateRateLimit(String identifier, int limitPerMin) {
        int effectiveLimit = limitPerMin > 0 ? limitPerMin : defaultRpm;
        String redisKey = "rate_limit:" + identifier;
        long nowEpoch = Instant.now().getEpochSecond();

        if (redisTemplate != null) {
            try {
                Long count = redisTemplate.opsForValue().increment(redisKey);
                if (count != null) {
                    if (count == 1) {
                        redisTemplate.expire(redisKey, Duration.ofMinutes(1));
                    }
                    Long ttlSeconds = redisTemplate.getExpire(redisKey);
                    long resetEpoch = nowEpoch + (ttlSeconds != null && ttlSeconds > 0 ? ttlSeconds : 60);
                    redisLastCheckHealthy = true;

                    long remaining = Math.max(0, effectiveLimit - count);
                    boolean allowed = count <= effectiveLimit;
                    return new RateLimitDecision(allowed, effectiveLimit, remaining, resetEpoch, "REDIS");
                }
            } catch (Exception ex) {
                if (redisLastCheckHealthy) {
                    log.warn("Redis unavailable for rate limiting ({}). Falling back to in-memory limiter.", ex.getMessage());
                }
                redisLastCheckHealthy = false;
            }
        } else {
            redisLastCheckHealthy = false;
        }

        return evaluateInMemory(redisKey, effectiveLimit, nowEpoch);
    }

    public RateLimitDecision checkRateLimit(String identifier, int limitPerMin) {
        RateLimitDecision decision = evaluateRateLimit(identifier, limitPerMin);
        if (!decision.allowed()) {
            log.warn("Rate limit exceeded [{}] for key: {} (limit={}/min)",
                    decision.mode(), identifier, decision.limit());
            throw new RateLimitExceededException(
                    "Rate limit exceeded: " + decision.limit() + " requests per minute allowed. Please wait before retrying.",
                    decision.limit(),
                    decision.resetEpochSeconds());
        }
        return decision;
    }

    public RateLimitDecision checkRateLimit(String identifier) {
        return checkRateLimit(identifier, defaultRpm);
    }

    public long getCurrentCount(String identifier) {
        String redisKey = "rate_limit:" + identifier;
        if (redisTemplate != null) {
            try {
                String value = redisTemplate.opsForValue().get(redisKey);
                if (value != null) {
                    return Long.parseLong(value);
                }
            } catch (Exception ignored) {
                // Fall back to memory map
            }
        }
        WindowCounter counter = fallbackCounters.get(redisKey);
        if (counter == null || counter.isExpired(Instant.now().getEpochSecond())) {
            return 0;
        }
        return counter.count.get();
    }

    public String getActiveMode() {
        if (redisTemplate == null) {
            return "IN_MEMORY_FALLBACK";
        }
        return redisLastCheckHealthy ? "REDIS" : "IN_MEMORY_FALLBACK";
    }

    private RateLimitDecision evaluateInMemory(String key, int limitPerMin, long nowEpoch) {
        cleanupExpiredEntriesIfNeeded(nowEpoch);

        WindowCounter counter = fallbackCounters.compute(key, (k, existing) -> {
            if (existing == null || existing.isExpired(nowEpoch)) {
                return new WindowCounter(nowEpoch + 60);
            }
            return existing;
        });

        long count = counter.count.incrementAndGet();
        long remaining = Math.max(0, limitPerMin - count);
        boolean allowed = count <= limitPerMin;
        return new RateLimitDecision(allowed, limitPerMin, remaining, counter.expiresAtEpochSeconds, "IN_MEMORY_FALLBACK");
    }

    private void cleanupExpiredEntriesIfNeeded(long nowEpoch) {
        if (fallbackCounters.size() > 5000) {
            fallbackCounters.entrySet().removeIf(entry -> entry.getValue().isExpired(nowEpoch));
        }
    }

    private static final class WindowCounter {
        private final long expiresAtEpochSeconds;
        private final AtomicLong count = new AtomicLong(0);

        private WindowCounter(long expiresAtEpochSeconds) {
            this.expiresAtEpochSeconds = expiresAtEpochSeconds;
        }

        private boolean isExpired(long nowEpoch) {
            return nowEpoch >= expiresAtEpochSeconds;
        }
    }

    public record RateLimitDecision(
            boolean allowed,
            long limit,
            long remaining,
            long resetEpochSeconds,
            String mode
    ) {}
}
