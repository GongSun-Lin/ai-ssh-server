package cn.csl.infrastructure.redis;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.BaseConfig;
import org.redisson.config.ClusterServersConfig;
import org.redisson.config.Config;
import org.redisson.config.SentinelServersConfig;
import org.redisson.config.SingleServerConfig;
import org.springframework.boot.data.redis.autoconfigure.DataRedisProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;

/**
 * Redisson 配置。
 *
 * <p>连接拓扑、认证、库号复用 Spring Boot 的 {@code spring.data.redis.*}：
 * 配置了 {@code cluster.nodes} 走集群，配置了 {@code sentinel.master} 走哨兵，否则走单机。
 * Redisson 专属连接池参数使用 {@code spring.data.redis.redisson.*}，未配置时取本类默认值。</p>
 */
@Slf4j
@Configuration
@Getter
@Setter
@ConfigurationProperties(prefix = "spring.data.redis.redisson")
public class RedissonConfig {

    private static final String REDIS_PROTOCOL_PREFIX = "redis://";
    private static final String REDISS_PROTOCOL_PREFIX = "rediss://";

    /**
     * 未配置 spring.data.redis.timeout 时的命令执行超时（毫秒）
     */
    private static final int DEFAULT_COMMAND_TIMEOUT = 3000;

    /**
     * 未配置 spring.data.redis.connect-timeout 时的建连超时（毫秒）
     */
    private static final int DEFAULT_CONNECT_TIMEOUT = 2000;

    /**
     * 连接重试次数
     */
    private int retryAttempts = 3;

    /**
     * 空闲连接超时（毫秒）
     */
    private int idleConnectionTimeout = 10000;

    /**
     * 单机模式：连接池最大连接数
     */
    private int connectionPoolSize = 32;

    /**
     * 单机模式：最小空闲连接数
     */
    private int connectionMinimumIdleSize = 8;

    /**
     * 集群/哨兵：主节点连接池最大连接数
     */
    private int masterConnectionPoolSize = 32;

    /**
     * 集群/哨兵：主节点最小空闲连接数
     */
    private int masterConnectionMinimumIdleSize = 8;

    /**
     * 集群/哨兵：从节点连接池最大连接数（读多写少时可调大）
     */
    private int slaveConnectionPoolSize = 32;

    /**
     * 集群/哨兵：从节点最小空闲连接数
     */
    private int slaveConnectionMinimumIdleSize = 8;

    /**
     * 订阅连接池最大连接数（锁释放通知、Topic 等）
     */
    private int subscriptionConnectionPoolSize = 16;

    /**
     * 订阅连接池最小空闲连接数
     */
    private int subscriptionConnectionMinimumIdleSize = 1;

    @Bean(destroyMethod = "shutdown")
    public RedissonClient redissonClient(DataRedisProperties properties) {
        Config config = new Config();

        // Redisson 4.x 统一在 Config 上配置认证信息
        if (StringUtils.isNotBlank(properties.getUsername())) {
            config.setUsername(properties.getUsername());
        }
        if (StringUtils.isNotBlank(properties.getPassword())) {
            config.setPassword(properties.getPassword());
        }

        int commandTimeout = toMillis(properties.getTimeout(), DEFAULT_COMMAND_TIMEOUT);
        int connectTimeout = toMillis(properties.getConnectTimeout(), DEFAULT_CONNECT_TIMEOUT);

        DataRedisProperties.Cluster cluster = properties.getCluster();
        DataRedisProperties.Sentinel sentinel = properties.getSentinel();

        if (cluster != null && CollectionUtils.isNotEmpty(cluster.getNodes())) {
            // 集群模式：cluster 只支持 0 号库，不支持切换数据库
            ClusterServersConfig serverConfig = config.useClusterServers()
                    .addNodeAddress(toAddresses(cluster.getNodes()));
            applyCommon(serverConfig, commandTimeout, connectTimeout);
            serverConfig.setMasterConnectionPoolSize(masterConnectionPoolSize)
                    .setMasterConnectionMinimumIdleSize(masterConnectionMinimumIdleSize)
                    .setSlaveConnectionPoolSize(slaveConnectionPoolSize)
                    .setSlaveConnectionMinimumIdleSize(slaveConnectionMinimumIdleSize)
                    .setSubscriptionConnectionPoolSize(subscriptionConnectionPoolSize)
                    .setSubscriptionConnectionMinimumIdleSize(subscriptionConnectionMinimumIdleSize);
            log.info("Redisson 初始化完成: cluster, nodes={}", cluster.getNodes().size());
        } else if (sentinel != null && StringUtils.isNotBlank(sentinel.getMaster())) {
            if (CollectionUtils.isEmpty(sentinel.getNodes())) {
                throw new IllegalStateException(
                        "已配置 spring.data.redis.sentinel.master，但 spring.data.redis.sentinel.nodes 为空");
            }
            SentinelServersConfig serverConfig = config.useSentinelServers()
                    .setMasterName(sentinel.getMaster())
                    .addSentinelAddress(toAddresses(sentinel.getNodes()))
                    .setDatabase(properties.getDatabase());
            // 哨兵节点自身的认证，可能与数据节点不同
            if (StringUtils.isNotBlank(sentinel.getUsername())) {
                serverConfig.setSentinelUsername(sentinel.getUsername());
            }
            if (StringUtils.isNotBlank(sentinel.getPassword())) {
                serverConfig.setSentinelPassword(sentinel.getPassword());
            }
            applyCommon(serverConfig, commandTimeout, connectTimeout);
            serverConfig.setMasterConnectionPoolSize(masterConnectionPoolSize)
                    .setMasterConnectionMinimumIdleSize(masterConnectionMinimumIdleSize)
                    .setSlaveConnectionPoolSize(slaveConnectionPoolSize)
                    .setSlaveConnectionMinimumIdleSize(slaveConnectionMinimumIdleSize)
                    .setSubscriptionConnectionPoolSize(subscriptionConnectionPoolSize)
                    .setSubscriptionConnectionMinimumIdleSize(subscriptionConnectionMinimumIdleSize);
            log.info("Redisson 初始化完成: sentinel, master={}, sentinels={}",
                    sentinel.getMaster(), sentinel.getNodes().size());
        } else {
            if (cluster != null) {
                log.warn("spring.data.redis.cluster 已配置但 nodes 为空，回退到单机模式");
            } else if (sentinel != null) {
                log.warn("spring.data.redis.sentinel 已配置但 master 为空，回退到单机模式");
            }
            SingleServerConfig serverConfig = config.useSingleServer()
                    .setAddress(REDIS_PROTOCOL_PREFIX + properties.getHost() + ":" + properties.getPort())
                    .setDatabase(properties.getDatabase());
            applyCommon(serverConfig, commandTimeout, connectTimeout);
            serverConfig.setConnectionPoolSize(connectionPoolSize)
                    .setConnectionMinimumIdleSize(connectionMinimumIdleSize)
                    .setSubscriptionConnectionPoolSize(subscriptionConnectionPoolSize)
                    .setSubscriptionConnectionMinimumIdleSize(subscriptionConnectionMinimumIdleSize);
            log.info("Redisson 初始化完成: single, address={}:{}",
                    properties.getHost(), properties.getPort());
        }

        return Redisson.create(config);
    }

    /**
     * 三种拓扑共有的超时与重试配置。
     */
    private <T extends BaseConfig<T>> void applyCommon(T serverConfig, int commandTimeout, int connectTimeout) {
        serverConfig.setConnectTimeout(connectTimeout)
                .setTimeout(commandTimeout)
                .setRetryAttempts(retryAttempts)
                .setIdleConnectionTimeout(idleConnectionTimeout);
    }

    private static int toMillis(Duration duration, int fallback) {
        if (duration == null || duration.isZero() || duration.isNegative()) {
            return fallback;
        }
        return (int) Math.min(duration.toMillis(), Integer.MAX_VALUE);
    }

    /**
     * 补齐协议前缀，兼容配置了 rediss:// 的 SSL 节点。
     */
    private static String[] toAddresses(List<String> nodes) {
        return nodes.stream()
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .map(node -> node.startsWith(REDIS_PROTOCOL_PREFIX) || node.startsWith(REDISS_PROTOCOL_PREFIX)
                        ? node
                        : REDIS_PROTOCOL_PREFIX + node)
                .toArray(String[]::new);
    }
}
