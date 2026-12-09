package com.tosan.client.redis.enumuration;

public enum RetryDelayType {
    /**
     * The same delay for every attempt.
     */
    CONSTANT,
    /**
     * Exponential backoff with moderate randomness.
     */
    EQUAL_JITTER,
    /**
     * Exponential backoff with complete randomization.
     */
    FULL_JITTER,
    /**
     * Exponential backoff influenced by the previous delay, with randomness.
     */
    DECORRELATED_JITTER
}
