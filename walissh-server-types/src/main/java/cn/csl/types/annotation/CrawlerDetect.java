package cn.csl.types.annotation;

import cn.csl.types.constant.RedisConstant;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.concurrent.TimeUnit;

/**
 * 反爬虫检测注解。
 * <p>基于 Redis 固定窗口计数器，按用户/IP 维度统计访问频率：
 * 恰好达到 {@link #warningCount()} 次时抛一次告警（不重复打断），
 * 超过 {@link #banCount()} 次时<b>踢下线 + 临时封禁</b>。</p>
 *
 * <p><b>处罚是两段式的，默认不会一上来就永久封号：</b></p>
 * <ol>
 *   <li><b>第一段（可逆）</b>：临时封禁 {@link #tempBanTime()}，到期自动解除，<b>不写库</b>。
 *       手抖、前端 bug、NAT 共享出口这类误伤，等一会儿就恢复，账号无损。</li>
 *   <li><b>第二段（不可逆）</b>：累计触发临时封禁达到 {@link #permanentBanThreshold()} 次，
 *       才踢下线并置为封禁状态（status = banned）。该阈值设为 {@code 0} 表示<b>永不自动永久封号</b>，
 *       完全交给人工处理。</li>
 * </ol>
 *
 * <p>注意：告警使用精确匹配（第 N 次提醒一次），避免封禁阈值之前反复打断用户。</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CrawlerDetect {

    /**
     * 计数 key，默认为空时自动使用「类全限定名.方法名」。
     * <p>支持 SpEL，可按方法参数动态取值，例如 {@code "'upload:' + #biz"}。</p>
     * <p>最终 Redis key =「{@link RedisConstant#CRAWLER_KEY_PREFIX} + 本属性 + 可选的用户 / IP 维度」。</p>
     * <p><b>本属性是不同接口的计数器相互隔离的依据。</b>它保证每个接口有自己的计数器；
     * 若所有接口共用同一个 baseKey，它们会共享同一份「用户级」配额 —— 用户在 A 接口访问
     * 几次就能把 B 接口的额度耗光。需要「同一接口下再按业务对象细分」时，用 SpEL 把业务
     * 标识拼进来。</p>
     */
    String key() default "";

    /**
     * 是否按用户计数（默认 true，取 {@code UserContext} 用户 ID）。
     * <p><b>匿名流量的处理：</b>开启 perUser 但取不到登录用户时，会自动<b>退化为按客户端 IP 计数</b>，
     * 而不是把所有匿名请求记到同一个 {@code anonymous} 计数器上 —— 后者会让全站匿名用户共享同一份
     * 配额，一个匿名爬虫就能把所有人一起拖下水，而爬虫最爱爬的正是匿名接口。
     * 只有在 IP 也取不到时（非 Web 上下文）才退化为不带维度的全局计数，并打 warn。</p>
     */
    boolean perUser() default true;

    /**
     * 是否按 IP 计数。
     * <p>与 perUser 可同时开启：key = {@code baseKey:user:{userId}:ip:{ip}}。
     * 不开启也没关系 —— 匿名流量会自动走 IP 维度，见 {@link #perUser()}。</p>
     */
    boolean perIp() default false;

    /**
     * 计数窗口时长（默认 1 分钟）
     */
    long window() default 1;

    /**
     * 窗口单位
     */
    TimeUnit timeUnit() default TimeUnit.MINUTES;

    /**
     * 计数器过期时间（秒），内部保证不小于窗口时长，防止窗口内 key 提前过期
     */
    long expireSeconds() default 180;

    /**
     * 告警阈值：恰好第 N 次访问时抛一次告警（不重复打断，直到触发封禁）
     */
    long warningCount() default 10;

    /**
     * 临时封禁阈值：窗口内访问次数<b>超过</b>该值就踢下线并临时封禁 {@link #tempBanTime()}
     */
    long banCount() default 20;

    /**
     * 临时封禁时长（默认 30 分钟）：到期自动解除，<b>不写库</b>。
     * <p>这是「第一段」处罚 —— 保证误伤可逆。真正不可逆的永久封号需要累计触发
     * {@link #permanentBanThreshold()} 次才会发生。</p>
     */
    long tempBanTime() default 30;

    /**
     * 临时封禁时长单位
     */
    TimeUnit tempBanTimeUnit() default TimeUnit.MINUTES;

    /**
     * 累计触发多少次「临时封禁」后升级为永久封号（默认 3）。
     * <ul>
     *   <li>{@code 0} — <b>永不自动永久封号</b>，只做临时封禁，永久封号完全交给人工（最保守）</li>
     *   <li>{@code > 0} — 累计触发达到该次数才写库置为封禁状态（status = banned）</li>
     * </ul>
     * <p>累计次数的观察窗口是固定的 7 天，目的是让偶发误伤随时间自然清零。</p>
     */
    long permanentBanThreshold() default 3;

    /**
     * 管理员是否豁免检测
     */
    boolean adminExempt() default true;

    /**
     * 告警提示语
     */
    String warningMessage() default "访问过于频繁，请稍后再试！";

    /**
     * 封禁提示语。
     * <p>注意两段式处罚下这条文案主要用于<b>第一段的临时封禁</b>，所以措辞应体现「稍后可恢复」。
     * 升级到永久封号时上层也会复用这条文案（用户后续会在登录/鉴权处被拦下）。</p>
     */
    String banMessage() default "访问过于频繁，已被临时限制访问，请稍后再试！";
}
