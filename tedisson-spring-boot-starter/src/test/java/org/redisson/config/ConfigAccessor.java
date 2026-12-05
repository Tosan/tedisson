package org.redisson.config;

public class ConfigAccessor {
    private ConfigAccessor() {
    }

    public static SingleServerConfig single(Config config) {
        return config.getSingleServerConfig();
    }

    public static ClusterServersConfig cluster(Config config) {
        return config.getClusterServersConfig();
    }

    public static SentinelServersConfig sentinel(Config config) {
        return config.getSentinelServersConfig();
    }

    public static MasterSlaveServersConfig masterSlave(Config config) {
        return config.getMasterSlaveServersConfig();
    }

    public static ReplicatedServersConfig replicated(Config config) {
        return config.getReplicatedServersConfig();
    }

    /**
     * Redisson.create() works on a copy of the Config, so this shows what really reaches the client.
     */
    public static Config copy(Config config) {
        return new Config(config);
    }
}
