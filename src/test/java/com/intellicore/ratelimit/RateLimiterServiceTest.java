package com.intellicore.ratelimit;

import com.intellicore.exception.RateLimitExceededException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.lang.reflect.Proxy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateLimiterServiceTest {

    private static ObjectProvider<RedisTemplate<String, String>> providerOf(RedisTemplate<String, String> template) {
        return new ObjectProvider<>() {
            @Override
            public RedisTemplate<String, String> getObject(Object... args) throws BeansException {
                return template;
            }

            @Override
            public RedisTemplate<String, String> getIfAvailable() throws BeansException {
                return template;
            }

            @Override
            public RedisTemplate<String, String> getIfUnique() throws BeansException {
                return template;
            }

            @Override
            public RedisTemplate<String, String> getObject() throws BeansException {
                return template;
            }
        };
    }

    @Test
    @DisplayName("Falls back to in-memory rate limiter when Redis is unavailable and enforces limit")
    void checkRateLimit_inMemoryFallback_enforcesLimit() {
        RateLimiterService service = new RateLimiterService(providerOf(null), 60);

        RateLimiterService.RateLimitDecision d1 = service.checkRateLimit("test-api:user:alice", 3);
        RateLimiterService.RateLimitDecision d2 = service.checkRateLimit("test-api:user:alice", 3);
        RateLimiterService.RateLimitDecision d3 = service.checkRateLimit("test-api:user:alice", 3);

        assertThat(d1.allowed()).isTrue();
        assertThat(d1.remaining()).isEqualTo(2);
        assertThat(d2.remaining()).isEqualTo(1);
        assertThat(d3.remaining()).isEqualTo(0);
        assertThat(d3.mode()).isEqualTo("IN_MEMORY_FALLBACK");

        assertThatThrownBy(() -> service.checkRateLimit("test-api:user:alice", 3))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("3 requests per minute");
    }

    @Test
    @DisplayName("Recovers gracefully when RedisTemplate throws RedisConnectionFailureException")
    void checkRateLimit_redisFailure_doesNotCrash() {
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> failingOps = (ValueOperations<String, String>) Proxy.newProxyInstance(
                ValueOperations.class.getClassLoader(),
                new Class<?>[]{ValueOperations.class},
                (proxy, method, args) -> {
                    throw new RedisConnectionFailureException("Connection refused");
                }
        );

        RedisTemplate<String, String> failingTemplate = new RedisTemplate<>() {
            @Override
            public ValueOperations<String, String> opsForValue() {
                return failingOps;
            }
        };

        RateLimiterService service = new RateLimiterService(providerOf(failingTemplate), 60);
        RateLimiterService.RateLimitDecision decision = service.checkRateLimit("api:ip:1.2.3.4", 2);

        assertThat(decision.allowed()).isTrue();
        assertThat(decision.mode()).isEqualTo("IN_MEMORY_FALLBACK");
        assertThat(service.getActiveMode()).isEqualTo("IN_MEMORY_FALLBACK");
    }
}
