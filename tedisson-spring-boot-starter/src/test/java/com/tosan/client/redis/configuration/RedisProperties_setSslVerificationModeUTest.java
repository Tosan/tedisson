package com.tosan.client.redis.configuration;

import com.tosan.client.redis.configuration.redisson.RedisProperties;
import org.junit.jupiter.api.Test;
import org.redisson.config.SslVerificationMode;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class RedisProperties_setSslVerificationModeUTest {
    private static RedisProperties bind(Map<String, String> properties) {
        Binder binder = new Binder(new MapConfigurationPropertySource(properties));
        return binder.bind("tedisson.redis", RedisProperties.class).orElseGet(RedisProperties::new);
    }

    @Test
    void notExplicitWhenPropertyIsNotConfigured() {
        RedisProperties redis = bind(Map.of("tedisson.redis.enabled", "true"));
        assertFalse(redis.isSslVerificationModeExplicit());
        assertEquals(SslVerificationMode.STRICT, redis.getSslVerificationMode());
    }

    @Test
    void explicitWhenPropertyIsConfiguredAsStrict() {
        RedisProperties redis = bind(Map.of("tedisson.redis.ssl-verification-mode", "STRICT"));
        assertTrue(redis.isSslVerificationModeExplicit());
        assertEquals(SslVerificationMode.STRICT, redis.getSslVerificationMode());
    }

    @Test
    void explicitWhenSetProgrammatically() {
        RedisProperties redis = new RedisProperties();
        redis.setSslVerificationMode(SslVerificationMode.CA_ONLY);
        assertTrue(redis.isSslVerificationModeExplicit());
    }
}
