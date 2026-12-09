package com.tosan.client.redis.configuration.redisson;

import com.tosan.client.redis.configuration.stream.StreamProperties;
import com.tosan.client.redis.enumuration.RedisConnectionType;
import lombok.AccessLevel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Setter;
import org.redisson.config.Config;
import org.redisson.config.SslVerificationMode;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

/**
 * @author R.Mehri
 * @since 5/30/2023
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class RedisProperties extends Config {

    /**
     * TedissonCacheManager implementation is specified from this config
     * true: redis
     * false: local
     */
    private boolean enabled = false;

    /**
     * Redis connection type
     * Each connection type have different configuration
     * Default is <code>SINGLE_NODE</code>
     */
    private RedisConnectionType connectionType = RedisConnectionType.SINGLE_NODE;

    /**
     * If a pooled connection is not used for a specified <code>timeout</code> period
     * and the current number of connections exceeds the minimum idle connections pool size,
     * it will be closed and removed from the pool.
     * Value in milliseconds.
     */
    private Integer idleConnectionTimeout = 10000;

    /**
     * Timeout during connecting to any Redis server.
     * Value in milliseconds.
     */
    private Integer connectTimeout = 10000;

    /**
     * Redis server response timeout. Starts to countdown when Redis command was successfully sent.
     * Value in milliseconds.
     */
    private Integer timeout = 3000;

    /**
     * Error will be thrown if Redis command can't be sent to Redis server after <code>retryAttempts</code>.
     * But if it sent successfully then <code>timeout</code> will be started.
     * <p>
     * Default is <code>3</code> attempts
     */
    private Integer retryAttempts = 3;

    /**
     * Defines time interval for another one attempt send Redis command
     * if it hasn't been sent already.
     * Default is <code>1500</code> milliseconds
     * Time in milliseconds
     */
    private Integer retryInterval = 1500;

    /**
     * Delay strategy for a new attempt to send a command.
     * When set it takes precedence over <code>retryInterval</code>.
     * When not set, a constant delay of <code>retryInterval</code> is used.
     */
    @NestedConfigurationProperty
    private RetryDelayProperties retryDelay;

    /**
     * Subscriptions per Redis connection limit
     */
    private Integer subscriptionsPerConnection = 5;

    /**
     * Name of client connection
     */
    private String clientName;

    /**
     * Enables SSL.
     * <p>
     * Default is <code>false</code>
     */
    private Boolean sslEnable = false;

    /**
     * Deprecated, use <code>ssl-verification-mode</code> instead.
     * Enables SSL endpoint identification (true maps to STRICT, false maps to NONE).
     * Only used when <code>ssl-verification-mode</code> is not set.
     * <p>
     * Default is <code>true</code>
     */
    private Boolean sslEnableEndpointIdentification = true;

    @Setter(AccessLevel.NONE)
    private boolean sslVerificationModeExplicit;
    /**
     * Defines PING command sending interval per connection to Redis.
     * <code>0</code> means disable.
     * <p>
     * Default is <code>30000</code>
     * Time in milliseconds
     */
    private Integer pingConnectionInterval = 10000;
    /**
     * Enables TCP keepAlive for connection
     * <p>
     * Default is <code>false</code>
     */
    private Boolean keepAlive = false;
    /**
     * Stream properties
     */
    @NestedConfigurationProperty
    private StreamProperties stream;
    /**
     * Sentinel servers properties
     */
    @NestedConfigurationProperty
    private SentinelServersProperties sentinelServers;
    /**
     * Master slave servers properties
     */
    @NestedConfigurationProperty
    private MasterSlaveServersProperties masterSlaveServers;
    /**
     * Single server properties
     */
    @NestedConfigurationProperty
    private SingleServerProperties singleServer;
    /**
     * cluster servers properties
     */
    @NestedConfigurationProperty
    private ClusterServersProperties clusterServers;
    /**
     * Replicated servers properties
     */
    @NestedConfigurationProperty
    private ReplicatedServersProperties replicatedServers;

    @Override
    public RedisProperties setSslVerificationMode(SslVerificationMode sslVerificationMode) {
        super.setSslVerificationMode(sslVerificationMode);
        this.sslVerificationModeExplicit = true;
        return this;
    }
}
