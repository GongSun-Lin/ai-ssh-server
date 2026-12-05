package cn.csl.types.annotation;

import cn.csl.types.lock.RedisLockType;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.concurrent.TimeUnit;

/**
 * redis 分布式锁注解。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RedisLock {

    /**
     * {@link #waitTime()} 的默认值。
     * <p>提取成常量是为了让编程式入口 {@code LockOptions.defaults()} 复用同一份定义 ——
     * 否则调了注解的默认值却漏了编程式那边，两条路径会静默不一致。</p>
     */
    long DEFAULT_WAIT_TIME = 1;

    /**
     * {@link #leaseTime()} 的默认值
     */
    long DEFAULT_LEASE_TIME = -1;

    /**
     * {@link #failMessage()} 的默认值
     */
    String DEFAULT_FAIL_MESSAGE = "请求失败，请稍后再试！";

    /**
     * 锁的 key，默认为空时自动使用「类全限定名.方法名」
     */
    String key() default "";

    /**
     * 等待时间（单位见 {@link #timeUnit()}）。
     * <p>{@code 0} 表示只尝试一次，抢不到立即失败；大于 0 表示最多等待这么久。</p>
     * <p>不提供「无限阻塞」选项：在 Web 请求线程里无限阻塞，一旦锁泄漏会让请求持续堆积，
     * 线程池被占满后故障半径从单个功能扩大到整个服务。确有需要请在专用组件里显式编写。</p>
     */
    long waitTime() default DEFAULT_WAIT_TIME;

    /**
     * 锁的超时时间。
     * <p>默认 -1，否则 Redisson 看门狗机制不会触发。</p>
     */
    long leaseTime() default DEFAULT_LEASE_TIME;

    /**
     * 时间单位
     */
    TimeUnit timeUnit() default TimeUnit.SECONDS;

    /**
     * 锁的类型
     */
    RedisLockType lockType() default RedisLockType.RE_ENTRANT_LOCK;

    /**
     * 是否按用户上锁，开启后自动在 key 后拼接「当前登录用户 ID」。
     * <p>拿不到当前用户时直接抛出未登录异常，不提供「降级跳过用户维度」的选项 ——
     * 那会让所有用户挤在同一把全局锁上串行，且只有一条 warn，线上表现为莫名的性能塌方。</p>
     */
    boolean perUser() default false;

    /**
     * 请求失败提示信息
     */
    String failMessage() default DEFAULT_FAIL_MESSAGE;
}
