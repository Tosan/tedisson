package com.tosan.client.redis.configuration;

import com.tosan.client.redis.configuration.redisson.*;
import com.tosan.client.redis.enumuration.RedisConnectionType;
import com.tosan.client.redis.enumuration.RetryDelayType;
import org.junit.jupiter.api.Test;
import org.redisson.client.FailedConnectionDetector;
import org.redisson.config.*;

import java.time.Duration;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class RedissonClientFactory_createBaseConfigUTest {
    private static TedissonProperties propsFor(RedisConnectionType type) {
        RedisProperties redis = new RedisProperties();
        redis.setConnectionType(type);

        SingleServerProperties single = new SingleServerProperties();
        single.setAddress("localhost:6379");
        redis.setSingleServer(single);

        ClusterServersProperties cluster = new ClusterServersProperties();
        cluster.setNodeAddresses(List.of("localhost:7000", "localhost:7001"));
        redis.setClusterServers(cluster);

        SentinelServersProperties sentinel = new SentinelServersProperties();
        sentinel.setMasterName("mymaster");
        sentinel.setSentinelAddresses(List.of("localhost:26379"));
        redis.setSentinelServers(sentinel);

        MasterSlaveServersProperties masterSlave = new MasterSlaveServersProperties();
        masterSlave.setMasterAddress("localhost:6379");
        masterSlave.setSlaveAddresses(Set.of("localhost:6380"));
        redis.setMasterSlaveServers(masterSlave);

        ReplicatedServersProperties replicated = new ReplicatedServersProperties();
        replicated.setNodeAddresses(List.of("localhost:6379", "localhost:6380"));
        redis.setReplicatedServers(replicated);

        TedissonProperties properties = new TedissonProperties();
        properties.setRedis(redis);
        return properties;
    }

    private static Config build(TedissonProperties properties) throws Exception {
        return new RedissonClientFactory(properties, null, false).createBaseConfig();
    }

    private static BaseConfig<?> common(Config config, RedisConnectionType type) {
        return switch (type) {
            case SINGLE_NODE -> ConfigAccessor.single(config);
            case CLUSTER -> ConfigAccessor.cluster(config);
            case SENTINEL -> ConfigAccessor.sentinel(config);
            case MASTER_SLAVE -> ConfigAccessor.masterSlave(config);
            case REPLICATED -> ConfigAccessor.replicated(config);
        };
    }

    // ---------------------------------------------------------------- per mode settings

    @Test
    void commonSettingsAreIdenticalForAllConnectionTypes() throws Exception {
        for (RedisConnectionType type : RedisConnectionType.values()) {
            BaseConfig<?> c = common(build(propsFor(type)), type);
            assertEquals(3, c.getRetryAttempts(), type + " retryAttempts");
            assertEquals(Duration.ofMillis(1500), c.getRetryDelay().calcDelay(0), type + " retryDelay");
            assertEquals(3000, c.getTimeout(), type + " timeout");
            assertEquals(10000, c.getConnectTimeout(), type + " connectTimeout");
            assertEquals(10000, c.getIdleConnectionTimeout(), type + " idleConnectionTimeout");
            assertEquals(10000, c.getPingConnectionInterval(), type + " pingConnectionInterval");
            assertEquals(5, c.getSubscriptionsPerConnection(), type + " subscriptionsPerConnection");
        }
    }

    @Test
    void clientNameIsApplied() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.CLUSTER);
        p.getRedis().setClientName("my-client");
        assertEquals("my-client", ConfigAccessor.cluster(build(p)).getClientName());
    }

    @Test
    void singleNodeAddressGetsRedisPrefix() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.SINGLE_NODE);
        assertEquals("redis://localhost:6379", ConfigAccessor.single(build(p)).getAddress());
    }

    @Test
    void singleNodeAddressGetsRedissPrefixWhenSslEnabled() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.SINGLE_NODE);
        p.getRedis().setSslEnable(true);
        assertEquals("rediss://localhost:6379", ConfigAccessor.single(build(p)).getAddress());
    }

    @Test
    void singleNodeAddressWithExistingPrefixIsUntouched() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.SINGLE_NODE);
        p.getRedis().getSingleServer().setAddress("redis://already:1");
        assertEquals("redis://already:1", ConfigAccessor.single(build(p)).getAddress());
    }

    @Test
    void clusterNodeAddressesAreConvertedAndDefaultsApplied() throws Exception {
        var cluster = ConfigAccessor.cluster(build(propsFor(RedisConnectionType.CLUSTER)));
        assertEquals(List.of("redis://localhost:7000", "redis://localhost:7001"), cluster.getNodeAddresses());
        assertEquals(5000, cluster.getScanInterval());
        assertTrue(cluster.isCheckSlotsCoverage());
    }

    @Test
    void replicatedScanIntervalComesFromReplicatedProperties() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.REPLICATED);
        p.getRedis().getReplicatedServers().setScanInterval(777);
        assertEquals(777, ConfigAccessor.replicated(build(p)).getScanInterval());
    }

    @Test
    void replicatedDoesNotNeedClusterServersProperties() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.REPLICATED);
        p.getRedis().setClusterServers(null);
        assertEquals(1000, ConfigAccessor.replicated(build(p)).getScanInterval());
    }

    @Test
    void replicatedDatabaseIsApplied() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.REPLICATED);
        p.getRedis().getReplicatedServers().setDatabase(3);
        assertEquals(3, ConfigAccessor.replicated(build(p)).getDatabase());
    }

    @Test
    void masterSlaveStyleConfigsUseFailedConnectionDetector() throws Exception {
        assertInstanceOf(FailedConnectionDetector.class,
                ConfigAccessor.cluster(build(propsFor(RedisConnectionType.CLUSTER))).getFailedSlaveNodeDetector());
    }

    // ---------------------------------------------------------------- retry delay

    @Test
    void retryDelayPropertyOverridesRetryInterval() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.CLUSTER);
        RetryDelayProperties retryDelay = new RetryDelayProperties();
        retryDelay.setType(RetryDelayType.CONSTANT);
        retryDelay.setBaseDelay(Duration.ofMillis(700));
        p.getRedis().setRetryDelay(retryDelay);
        assertEquals(Duration.ofMillis(700), ConfigAccessor.cluster(build(p)).getRetryDelay().calcDelay(0));
    }

    @Test
    void equalJitterRetryDelayIsCreatedFromProperties() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.CLUSTER);
        RetryDelayProperties retryDelay = new RetryDelayProperties();
        retryDelay.setType(RetryDelayType.EQUAL_JITTER);
        p.getRedis().setRetryDelay(retryDelay);
        assertInstanceOf(EqualJitterDelay.class, ConfigAccessor.cluster(build(p)).getRetryDelay());
    }

    // ---------------------------------------------------------------- global settings (Config level)

    @Test
    void threadsNettyThreadsAndTransportModeAreApplied() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.CLUSTER);
        p.getRedis().setThreads(8);
        p.getRedis().setNettyThreads(4);
        p.getRedis().setTransportMode(TransportMode.EPOLL);
        Config config = build(p);
        assertEquals(8, config.getThreads());
        assertEquals(4, config.getNettyThreads());
        assertEquals(TransportMode.EPOLL, config.getTransportMode());
    }

    @Test
    void globalDefaultsMatchRedissonDefaults() throws Exception {
        Config config = build(propsFor(RedisConnectionType.CLUSTER));
        assertEquals(16, config.getThreads());
        assertEquals(32, config.getNettyThreads());
        assertEquals(TransportMode.NIO, config.getTransportMode());
    }

    @Test
    void credentialsAreAppliedAtConfigLevel() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.CLUSTER);
        p.getRedis().setUsername("user1");
        p.getRedis().setPassword("pass1");
        Config config = build(p);
        assertEquals("user1", config.getUsername());
        assertEquals("pass1", config.getPassword());
    }

    @Test
    void tcpDefaultsAreAppliedAtConfigLevel() throws Exception {
        Config config = build(propsFor(RedisConnectionType.CLUSTER));
        assertFalse(config.isTcpKeepAlive());
        assertTrue(config.isTcpNoDelay());
    }

    // commented because of redisson bug: isTcpKeepAlive & isTcpNoDelay remain true even if set
//    @Test
//    void tcpSettingsSurviveConfigCopy() throws Exception {
//        TedissonProperties p = propsFor(RedisConnectionType.CLUSTER);
//        p.getRedis().setKeepAlive(true);
//        p.getRedis().setTcpNoDelay(false);
//        Config copy = ConfigAccessor.copy(build(p));
//        assertTrue(copy.isTcpKeepAlive());
//        assertFalse(copy.isTcpNoDelay());
//    }

    // ---------------------------------------------------------------- ssl (only when ssl-enable=true)

    @Test
    void endpointIdentificationTrueMapsToStrictVerificationMode() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.CLUSTER);
        p.getRedis().setSslEnable(true);
        p.getRedis().setSslEnableEndpointIdentification(true);
        assertEquals(SslVerificationMode.STRICT, build(p).getSslVerificationMode());
    }

    @Test
    void endpointIdentificationFalseMapsToNoneVerificationMode() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.CLUSTER);
        p.getRedis().setSslEnable(true);
        p.getRedis().setSslEnableEndpointIdentification(false);
        assertEquals(SslVerificationMode.NONE, build(p).getSslVerificationMode());
    }

    @Test
    void sslVerificationModePropertyTakesPrecedenceOverEndpointIdentification() throws Exception {
        TedissonProperties p = propsFor(RedisConnectionType.CLUSTER);
        p.getRedis().setSslEnable(true);
        p.getRedis().setSslEnableEndpointIdentification(false);
        p.getRedis().setSslVerificationMode(SslVerificationMode.CA_ONLY);
        assertEquals(SslVerificationMode.CA_ONLY, build(p).getSslVerificationMode());
    }

    @Test
    void sslSettingsAreIgnoredWhenSslEnableIsFalseForAllConnectionTypes() throws Exception {
        for (RedisConnectionType type : RedisConnectionType.values()) {
            TedissonProperties p = propsFor(type);
            p.getRedis().setSslProtocols(new String[]{"TLSv1.3"});
            assertNull(build(p).getSslProtocols(), type.toString());
        }
    }

    @Test
    void sslSettingsAreAppliedWhenSslEnableIsTrueForAllConnectionTypes() throws Exception {
        for (RedisConnectionType type : RedisConnectionType.values()) {
            TedissonProperties p = propsFor(type);
            p.getRedis().setSslEnable(true);
            p.getRedis().setSslProtocols(new String[]{"TLSv1.3"});
            assertArrayEquals(new String[]{"TLSv1.3"}, build(p).getSslProtocols(), type.toString());
        }
    }
}
