package com.tosan.client.redis.configuration.redisson;

import com.tosan.client.redis.enumuration.RetryDelayType;
import lombok.Data;

import java.time.Duration;

@Data
public class RetryDelayProperties {

    /**
     * Strategy type
     */
    private RetryDelayType type = RetryDelayType.CONSTANT;

    /**
     * Base delay. For CONSTANT it is the fixed delay (defaults to retryInterval or 1500ms),
     * for the jitter strategies it defaults to 1s.
     */
    private Duration baseDelay;

    /**
     * Maximum delay, used by the jitter strategies only. Defaults to 2s.
     */
    private Duration maxDelay;
}
