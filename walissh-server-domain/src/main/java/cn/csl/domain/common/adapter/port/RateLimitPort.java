package cn.csl.domain.common.adapter.port;

import java.time.Duration;

/**
 * 分布式限流端口。
 * <p>由 infrastructure 用 Redisson 实现，trigger 的 {@code @RateLimit} 切面只依赖本接口。</p>
 */
public interface RateLimitPort {

    /**
     * 尝试获取限流许可。
     *
     * @param key          限流 key（已包含前缀与维度）
     * @param rate         时间窗口内允许的许可总数
     * @param rateInterval 时间窗口
     * @param maxWaitMs    最大等待毫秒数；{@code <= 0} 表示不等待、立即返回
     * @param permits      本次需要获取的许可数（≥ 1）
     * @return true = 获取到许可（放行），false = 被限流
     */
    boolean tryAcquire(String key, long rate, Duration rateInterval, long maxWaitMs, int permits);
}
