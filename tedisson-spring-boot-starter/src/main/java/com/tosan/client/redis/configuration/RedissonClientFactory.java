package com.tosan.client.redis.configuration;

import com.tosan.client.redis.configuration.redisson.*;
import com.tosan.client.redis.exception.TedissonException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.client.FailedConnectionDetector;
import org.redisson.config.*;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * @author R.Mehri
 * @since 06/01/2021
 */
@Slf4j
public class RedissonClientFactory {
    private static final String REDIS_PROTOCOL_PREFIX = "redis://";
    private static final String REDISS_PROTOCOL_PREFIX = "rediss://";
    private final TedissonProperties tedissonProperties;
    private final List<TedissonPropertiesCustomizer> customizers;
    private RedissonClient redisClient;

    public RedissonClientFactory(TedissonProperties tedissonProperties, List<TedissonPropertiesCustomizer> customizers) throws TedissonException {
        this(tedissonProperties, customizers, true);
    }

    RedissonClientFactory(TedissonProperties tedissonProperties, List<TedissonPropertiesCustomizer> customizers, boolean connect) throws TedissonException {
        this.tedissonProperties = tedissonProperties;
        this.customizers = customizers;
        if (connect) {
            createInstance();
        }
    }

    Config createBaseConfig() {
        if (tedissonProperties.getRedis().getConnectionType() == null) {
            return getSingleNodeRedissonConfig();
        }
        return switch (tedissonProperties.getRedis().getConnectionType()) {
            case SINGLE_NODE -> getSingleNodeRedissonConfig();
            case CLUSTER -> getClusterRedissonConfig();
            case SENTINEL -> getSentinelRedissonConfig();
            case MASTER_SLAVE -> getMasterSlaveRedissonConfig();
            case REPLICATED -> getReplicatedRedissonConfig();
        };
    }

    private void createInstance() throws TedissonException {
        Config config = createBaseConfig();
        try {
            config.setThreads(tedissonProperties.getRedis().getThreads());
            config.setNettyThreads(tedissonProperties.getRedis().getNettyThreads());
            config.setTransportMode(tedissonProperties.getRedis().getTransportMode());
            if (CollectionUtils.isNotEmpty(customizers)) {
                for (TedissonPropertiesCustomizer customizer : customizers) {
                    customizer.customize(config);
                }
            }
            redisClient = Redisson.create(config);
        } catch (Exception e) {
            throw new TedissonException("Could not connect to redis server!");
        }
        log.info("Successfully connected to redis server!");
    }

    public RedissonClient getInstance() {
        return redisClient;
    }

    private Config getSingleNodeRedissonConfig() {
        Config config = new Config();
        SingleServerConfig singleServerConfig = config.useSingleServer();
        if (isSslEnabled()) {
            applySslSettings(singleServerConfig);
        }
        applyCommonSettings(singleServerConfig);
        SingleServerProperties single = tedissonProperties.getRedis().getSingleServer();
        singleServerConfig.setAddress(convertAddress(single.getAddress()))
                .setDatabase(single.getDatabase())
                .setConnectionMinimumIdleSize(single.getConnectionMinimumIdleSize())
                .setConnectionPoolSize(single.getConnectionPoolSize())
                .setSubscriptionConnectionMinimumIdleSize(single.getSubscriptionConnectionMinimumIdleSize())
                .setSubscriptionConnectionPoolSize(single.getSubscriptionConnectionPoolSize())
                .setDnsMonitoringInterval(single.getDnsMonitoringInterval());
        return config;
    }

    private Config getMasterSlaveRedissonConfig() {
        Config config = new Config();
        MasterSlaveServersConfig masterSlaveServersConfig = config.useMasterSlaveServers();
        applySslSettings(masterSlaveServersConfig);
        applyCommonSettings(masterSlaveServersConfig);
        MasterSlaveServersProperties masterSlave = tedissonProperties.getRedis().getMasterSlaveServers();
        applyMasterSlaveSettings(masterSlaveServersConfig, masterSlave);
        masterSlaveServersConfig.setMasterAddress(convertAddress(masterSlave.getMasterAddress()))
                .setDatabase(masterSlave.getDatabase())
                .setSlaveAddresses(getConvertedAddresses(masterSlave.getSlaveAddresses()));
        return config;
    }

    private Config getSentinelRedissonConfig() {
        Config config = new Config();
        SentinelServersConfig sentinelServersConfig = config.useSentinelServers();
        applySslSettings(sentinelServersConfig);
        applyCommonSettings(sentinelServersConfig);
        SentinelServersProperties sentinel = tedissonProperties.getRedis().getSentinelServers();
        applyMasterSlaveSettings(sentinelServersConfig, sentinel);
        sentinelServersConfig.setNatMapper(sentinel.getNatMapper())
                .setMasterName(sentinel.getMasterName())
                .setSentinelUsername(sentinel.getSentinelUsername())
                .setSentinelPassword(sentinel.getSentinelPassword())
                .setDatabase(sentinel.getDatabase())
                .setScanInterval(sentinel.getScanInterval())
                .setCheckSentinelsList(sentinel.getCheckSentinelsList())
                .setCheckSlaveStatusWithSyncing(sentinel.getCheckSlaveStatusWithSyncing())
                .setSentinelsDiscovery(sentinel.getSentinelsDiscovery())
                .setSentinelAddresses(getConvertedAddresses(sentinel.getSentinelAddresses()));
        return config;
    }

    private Config getClusterRedissonConfig() {
        Config config = new Config();
        ClusterServersConfig clusterServersConfig = config.useClusterServers();
        applySslSettings(clusterServersConfig);
        applyCommonSettings(clusterServersConfig);
        ClusterServersProperties cluster = tedissonProperties.getRedis().getClusterServers();
        applyMasterSlaveSettings(clusterServersConfig, cluster);
        clusterServersConfig.setNatMapper(cluster.getNatMapper())
                .setScanInterval(cluster.getScanInterval())
                .setCheckSlotsCoverage(cluster.getCheckSlotsCoverage())
                .setNodeAddresses(getConvertedAddresses(cluster.getNodeAddresses()));
        return config;
    }

    private Config getReplicatedRedissonConfig() {
        Config config = new Config();
        ReplicatedServersConfig replicatedServersConfig = config.useReplicatedServers();
        applySslSettings(replicatedServersConfig);
        applyCommonSettings(replicatedServersConfig);
        ReplicatedServersProperties replicated = tedissonProperties.getRedis().getReplicatedServers();
        applyMasterSlaveSettings(replicatedServersConfig, replicated);
        replicatedServersConfig.setScanInterval(replicated.getScanInterval()).setDatabase(replicated.getDatabase())
                .setNodeAddresses(getConvertedAddresses(replicated.getNodeAddresses()));
        return config;
    }

    private boolean isSslEnabled() {
        return Boolean.TRUE.equals(tedissonProperties.getRedis().getSslEnable());
    }

    private void applySslSettings(BaseConfig<?> baseConfig) {
        RedisProperties redis = tedissonProperties.getRedis();
        baseConfig.setSslVerificationMode(resolveSslVerificationMode(redis));
        baseConfig.setSslKeystore(redis.getSslKeystore());
        baseConfig.setSslKeystorePassword(redis.getSslKeystorePassword());
        baseConfig.setSslTruststorePassword(redis.getSslTruststorePassword());
        baseConfig.setSslTruststore(redis.getSslTruststore());
        baseConfig.setSslProtocols(redis.getSslProtocols());
        baseConfig.setSslProvider(redis.getSslProvider());
    }

    private SslVerificationMode resolveSslVerificationMode(RedisProperties redis) {
        if (redis.getSslVerificationMode() != null) {
            return redis.getSslVerificationMode();
        }
        return Boolean.FALSE.equals(redis.getSslEnableEndpointIdentification())
                ? SslVerificationMode.NONE
                : SslVerificationMode.STRICT;
    }

    private void applyCommonSettings(BaseConfig<?> baseConfig) {
        RedisProperties redis = tedissonProperties.getRedis();
        baseConfig.setUsername(redis.getUsername());
        baseConfig.setPassword(redis.getPassword());
        baseConfig.setConnectTimeout(orDefault(redis.getConnectTimeout(), 1000));
        baseConfig.setPingConnectionInterval(orDefault(redis.getPingConnectionInterval(), 10000));
        baseConfig.setSubscriptionsPerConnection(orDefault(redis.getSubscriptionsPerConnection(), 5));
        baseConfig.setTimeout(orDefault(redis.getTimeout(), 3000));
        baseConfig.setRetryAttempts(orDefault(redis.getRetryAttempts(), 3));
        baseConfig.setRetryDelay(createRetryDelay());
        baseConfig.setKeepAlive(orDefault(redis.getKeepAlive(), false));
        baseConfig.setIdleConnectionTimeout(orDefault(redis.getIdleConnectionTimeout(), 1000));
        baseConfig.setTcpNoDelay(redis.getTcpNoDelay());
        baseConfig.setClientName(redis.getClientName());
    }

    private DelayStrategy createRetryDelay() {
        RedisProperties redis = tedissonProperties.getRedis();
        RetryDelayProperties retryDelay = redis.getRetryDelay();
        Duration legacyDelay = Duration.ofMillis(orDefault(redis.getRetryInterval(), 1500));
        if (retryDelay == null || retryDelay.getType() == null) {
            return new ConstantDelay(legacyDelay);
        }
        Duration baseDelay = orDefault(retryDelay.getBaseDelay(), Duration.ofSeconds(1));
        Duration maxDelay = orDefault(retryDelay.getMaxDelay(), Duration.ofSeconds(2));
        return switch (retryDelay.getType()) {
            case CONSTANT -> new ConstantDelay(orDefault(retryDelay.getBaseDelay(), legacyDelay));
            case EQUAL_JITTER -> new EqualJitterDelay(baseDelay, maxDelay);
            case FULL_JITTER -> new FullJitterDelay(baseDelay, maxDelay);
            case DECORRELATED_JITTER -> new DecorrelatedJitterDelay(baseDelay, maxDelay);
        };
    }

    private void applyMasterSlaveSettings(BaseMasterSlaveServersConfig<?> config, BaseMasterSlaveServersProperties properties) {
        config.setSlaveConnectionMinimumIdleSize(properties.getSlaveConnectionMinimumIdleSize());
        config.setSlaveConnectionPoolSize(properties.getSlaveConnectionPoolSize());
        config.setFailedSlaveReconnectionInterval(properties.getFailedSlaveReconnectionInterval());
        config.setFailedSlaveNodeDetector(new FailedConnectionDetector(properties.getFailedSlaveCheckInterval()));
        config.setMasterConnectionMinimumIdleSize(properties.getMasterConnectionMinimumIdleSize());
        config.setMasterConnectionPoolSize(properties.getMasterConnectionPoolSize());
        config.setReadMode(properties.getReadMode());
        config.setSubscriptionMode(properties.getSubscriptionMode());
        config.setSubscriptionConnectionMinimumIdleSize(properties.getSubscriptionConnectionMinimumIdleSize());
        config.setSubscriptionConnectionPoolSize(properties.getSubscriptionConnectionPoolSize());
        config.setDnsMonitoringInterval(properties.getDnsMonitoringInterval());
    }

    private String convertAddress(String address) {
        if (!address.startsWith(REDIS_PROTOCOL_PREFIX) && !address.startsWith(REDISS_PROTOCOL_PREFIX)) {
            if (isSslEnabled()) {
                return REDISS_PROTOCOL_PREFIX + address;
            } else {
                return REDIS_PROTOCOL_PREFIX + address;
            }
        }
        return address;
    }

    private List<String> getConvertedAddresses(List<String> addresses) {
        List<String> convertedAddresses;
        if (CollectionUtils.isEmpty(addresses)) {
            return null;
        }
        convertedAddresses = new ArrayList<>();
        for (String address : addresses) {
            convertedAddresses.add(convertAddress(address));
        }
        return convertedAddresses;
    }

    private Set<String> getConvertedAddresses(Set<String> addresses) {
        Set<String> convertedAddresses;
        if (CollectionUtils.isEmpty(addresses)) {
            return null;
        }
        convertedAddresses = new HashSet<>();
        for (String address : addresses) {
            convertedAddresses.add(convertAddress(address));
        }
        return convertedAddresses;
    }

    private <T> T orDefault(T value, T fallback) {
        return value != null ? value : fallback;
    }
}
