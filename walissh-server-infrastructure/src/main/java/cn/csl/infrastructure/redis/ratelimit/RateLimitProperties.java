package cn.csl.infrastructure.redis.ratelimit;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 限流配置。
 * <p>这里<b>只放运行时策略</b> —— 即需要「不改代码就能调整」的东西。限流 key 的前缀属于编译期的
 * 命名空间，放在 {@code RedisConstant.RATE_LIMIT_KEY_PREFIX} 常量里就够了。两者性质不同，
 * 归宿也不同。</p>
 */
@Component
@ConfigurationProperties(prefix = "rate-limit")
@Data
public class RateLimitProperties {

    /**
     * Redis 异常时的降级策略：
     * <ul>
     *   <li>{@code true}（默认）— <b>放行</b>，保业务可用性。代价是 Redis 不可用期间限流形同不存在</li>
     *   <li>{@code false} — <b>拒绝</b>，保防护。代价是 Redis 抖动会让所有被限流保护的接口集体
     *       返回「请求过于频繁」，等于给 Redis 加了硬依赖</li>
     * </ul>
     * <p><b>这个开关是应急用的</b>（大促防刷、正在被攻击时临时切换），需要能热更新才有意义；
     * 不建议把 {@code false} 作为常态配置 —— 那等于把「限流失效」换成了「接口不可用」。</p>
     */
    private boolean failOpen = true;
}
