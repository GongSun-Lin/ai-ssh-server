package cn.csl.types.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 分布式限流注解 —— 只负责「限速」。
 * <p><b>职责边界：</b>本注解只做流量整形 —— 超出速率就拒绝，下一个窗口自动恢复。
 * 它<b>不封禁</b>，也<b>不降级</b>。</p>
 * <ul>
 *   <li>需要「判定恶意 + 封号」请用 {@link CrawlerDetect}：那是门禁，形态是二值的
 *       （放行 / 封禁），和限速不是同一维度的事，无法互相替代。</li>
 *   <li>需要自定义被限流时的<b>响应体</b>，请在全局异常处理器里处理
 *       {@code TOO_MANY_REQUESTS} —— 那才是「拒绝长什么样」该管的地方。</li>
 * </ul>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    /**
     * 限流 key，默认为空时自动使用「类全限定名.方法名」。
     * <p>最终 Redis key =「全局前缀（{@code RedisConstant.RATE_LIMIT_KEY_PREFIX}）+ 本属性
     * （支持 SpEL）+ 可选的用户 / IP 维度」，末尾还会追加上一个「配置指纹」后缀。</p>
     */
    String key() default "";

    // region 每 intervalSeconds 秒 最多发放 rate 个请求

    /**
     * 速率（许可数）
     */
    long rate() default 5;

    /**
     * 限流时间窗口（秒），与 rate 配合使用，默认 1。
     * <p>最终效果：每 intervalSeconds 秒内最多允许 rate 次请求。</p>
     */
    long intervalSeconds() default 1;

    // endregion

    /**
     * 获取许可的最大等待时间（毫秒）。
     * <ul>
     *   <li>{@code <= 0}（默认）— 立即返回，获取不到许可直接限流（快速失败，非阻塞）</li>
     *   <li>{@code > 0} — 最多等待指定的毫秒数，超时则限流</li>
     * </ul>
     * <p>不提供「无限等待」：限流器的职责是<b>卸载</b>流量而不是<b>排队</b>。无限等待会把请求
     * 线程一直挂在限流器上，在 Web 请求路径中可能耗尽线程池，把单个接口的限流问题放大成
     * 整个服务不可用。</p>
     */
    long maxWaitMs() default 0;

    /**
     * 是否按用户限流，开启后自动在 key 后拼接「用户 ID」。
     * <p>示例：key="gen", perUser=true → 实际 key 为 "gen:123"。</p>
     * <p><b>匿名流量的处理：</b>开启 perUser 但取不到登录用户时（验证码、登录这类匿名接口），
     * 会自动<b>退化为按客户端 IP 限流</b>，而不是退化成不带任何维度的全局 key ——
     * 后者会让所有匿名用户共享同一份配额，一个匿名客户端就能耗尽所有人的额度，
     * 把限流保护变成 DoS 放大器。只有在 IP 也取不到时（非 Web 上下文）才退化为全局，并打 warn。</p>
     */
    boolean perUser() default true;

    /**
     * 限流提示信息
     */
    String message() default "请求过于频繁，请稍后再试！";

    /**
     * 是否按客户端 IP 限流，开启后自动在 key 后拼接「IP」。
     * <p>与 perUser 可同时开启：key = baseKey:userId:ip。</p>
     */
    boolean perIp() default false;

    /**
     * 每次请求消耗的许可数
     */
    int permits() default 1;

    /**
     * 是否管理员豁免限流
     */
    boolean adminExempt() default true;
}
