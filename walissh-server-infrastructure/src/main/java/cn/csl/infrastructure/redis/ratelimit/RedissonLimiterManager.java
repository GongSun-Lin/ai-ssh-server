package cn.csl.infrastructure.redis.ratelimit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RRateLimiter;
import org.redisson.api.RateType;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Redisson 限流器。
 * <p><b>关于 key：</b>传入的 {@code key} 会被追加一个「配置指纹」后缀，再作为真正的 Redis key。
 * 例如传入 {@code ratelimit:upload:123}、配置为 {@code 5/1s/OVERALL}，实际落到 Redis 的是
 * {@code ratelimit:upload:123:v5-1000-OVERALL}。这是为了让「改限流阈值」能立即生效。</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RedissonLimiterManager {

    /**
     * 空闲多久后由 Redis 自动回收限流器。
     * <p>取值必须远大于 {@code intervalSeconds}：限流器状态被过早回收会丢失已消耗的许可计数，
     * 相当于在那个瞬间额外放行了一批流量。它的作用是回收「按用户维度的短生命周期限流器」，
     * 不是控制限流精度。</p>
     */
    private static final Duration IDLE_EXPIRE = Duration.ofMinutes(10);

    /**
     * 日志节流步长：降级期间每累计这么多次打一条日志。
     */
    private static final long DEGRADE_LOG_INTERVAL = 1000;

    private final RedissonClient redissonClient;
    private final RateLimitProperties rateLimitProperties;

    /**
     * 累计降级次数（进程内计数）。
     */
    private final AtomicLong degradeCount = new AtomicLong(0);

    /**
     * 执行限流检查（默认快速失败 + 单许可）
     *
     * @param key          限流 key
     * @param rate         时间窗口内的许可总数
     * @param rateInterval 时间窗口
     * @param type         限流类型
     * @return true = 获取到许可（放行），false = 被限流
     */
    public boolean doRateLimit(String key, long rate, Duration rateInterval, RateType type) {
        return doRateLimit(key, rate, rateInterval, type, 0, 1);
    }

    /**
     * 执行限流检查（增强版，支持超时策略与多许可）。
     * <p><b>注意：传入的 key 会被追加一个「配置指纹」后缀，再作为真正的 Redis key。</b>
     * 指纹 = {@code trySetRate} 的全部三个参数（rate / interval / type），
     * 例如 {@code ratelimit:upload:123:v5-1000-OVERALL}。</p>
     * <p><b>为什么要这样：</b>{@code trySetRate} 幂等（已存在则不改），{@code setRate} 会重置
     * 已消耗的许可（不能每请求用），所以配置一旦写入 Redis 就固化了 —— 改注解里的阈值后旧配置
     * 会被一直沿用，除非该 key 空闲过期，而 7×24 的高流量接口可能永远不空闲。把配置并入 key
     * 之后，配置一变 key 就变，自然切到新限流器、旧的自然回收，
     * <b>不再依赖「接口会空闲」这个前提</b>。</p>
     * <p>指纹不包含 permits / maxWaitMs：那两个是按请求读取的，本就即时生效。</p>
     *
     * @param key          限流 key（不含配置指纹）
     * @param rate         时间窗口内的许可总数
     * @param rateInterval 时间窗口
     * @param type         限流类型
     * @param maxWaitMs    最大等待毫秒数；{@code <= 0} = 不等待、立即返回（快速失败）
     * @param permits      本次需要获取的许可数（≥ 1）
     * @return true = 获取到许可（放行），false = 被限流
     */
    public boolean doRateLimit(String key, long rate, Duration rateInterval, RateType type,
                               long maxWaitMs, int permits) {
        // 配置指纹：与 trySetRate 的三个参数一一对应。
        // 拼进 key 而不是靠 setRate 刷新，是为了让阈值变更立即生效、且不重置已消耗的许可。
        String configKey = key + ":v" + rate + "-" + rateInterval.toMillis() + "-" + type.name();
        try {
            RRateLimiter rateLimiter = redissonClient.getRateLimiter(configKey);

            // 初始化限流器：trySetRate 是幂等的 —— 已存在则直接返回 false 且不改动任何状态，
            // 所以放在请求路径上是官方推荐的用法。
            // keepAliveTime：空闲超过该时长的限流器由 Redis 自动回收，避免按用户维度的短生命周期
            // 限流器堆积。
            boolean initialized = rateLimiter.trySetRate(type, rate, rateInterval, IDLE_EXPIRE);
            if (initialized) {
                log.info("限流器初始化 key={}, rate={}/{}, type={}",
                        configKey, rate, rateInterval.getSeconds(), type);
            }

            // 获取许可：
            //   rate         = 时间窗口内的总许可数
            //   permits      = 本次请求要拿走的许可数（拿完即被限流）
            //   rateInterval = 每多久补充 rate 个许可
            // RRateLimiter#tryAcquire 本身即非阻塞（获取不到立即返回 false），
            // 带 Duration 的重载才会在给定时长内等待。
            return maxWaitMs > 0
                    ? rateLimiter.tryAcquire(permits, Duration.ofMillis(maxWaitMs))
                    : rateLimiter.tryAcquire(permits);
        } catch (Exception e) {
            return degrade(configKey, e);
        }
    }

    /**
     * Redis 异常时的降级处理。
     * <p><b>策略</b>由 {@code rate-limit.fail-open} 决定，默认放行 —— 限流是保护措施，
     * 让它的故障连带业务一起挂掉是本末倒置。但代价是 Redis 不可用期间限流<b>形同不存在</b>，
     * 所以必须让这件事可见，否则就成了静默失效。</p>
     * <p><b>日志做了节流</b>：首次带完整堆栈（用于定位），之后每 {@link #DEGRADE_LOG_INTERVAL}
     * 次打一条不带堆栈、但带累计次数的日志 —— 既不淹没问题，又能一眼看出降级的规模。</p>
     */
    private boolean degrade(String key, Exception e) {
        long total = degradeCount.incrementAndGet();
        boolean failOpen = rateLimitProperties.isFailOpen();
        if (total == 1) {
            log.warn("限流器异常，开始降级（fail-open={}）key={}", failOpen, key, e);
        } else if (total % DEGRADE_LOG_INTERVAL == 0) {
            log.warn("限流器异常持续中：累计降级 {} 次，fail-open={}，key={}", total, failOpen, key);
        }
        return failOpen;
    }
}
