package cn.csl.infrastructure.redis.ratelimit;

import cn.csl.domain.common.adapter.port.RateLimitPort;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RateType;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 限流端口实现：基于 Redisson RRateLimiter。
 */
@Component
@RequiredArgsConstructor
public class RedissonRateLimitAdapter implements RateLimitPort {

    private final RedissonLimiterManager redissonLimiterManager;

    /**.
     * 尝试获取许可
     * @param key          限流 key（已包含前缀与维度）
     * @param rate         时间窗口内允许的许可总数
     * @param rateInterval 时间窗口
     * @param maxWaitMs    最大等待毫秒数；{@code <= 0} 表示不等待、立即返回
     * @param permits      本次需要获取的许可数（≥ 1）
     * @return
     */
    @Override
    public boolean tryAcquire(String key, long rate, Duration rateInterval, long maxWaitMs, int permits) {
        // 限流类型固定 OVERALL：配额在全部署范围共享，属于基础设施层面的配额，不是调用点决策。
        return redissonLimiterManager.doRateLimit(
                key, rate, rateInterval, RateType.OVERALL, maxWaitMs, permits);
    }
}
