package cn.csl.types.utils;

import lombok.experimental.UtilityClass;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.context.expression.MethodBasedEvaluationContext;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.Expression;
import org.springframework.expression.TypedValue;
import org.springframework.expression.spel.standard.SpelExpressionParser;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SpEL 表达式解析工具类。
 * <p>用于在注解（如 {@code @RedisLock}、{@code @RateLimit}）中按方法参数动态解析 key，
 * 例如 {@code "order:" + #orderId}。方法参数按名字绑定到表达式上下文
 * （也支持 {@code #p0} / {@code #a0} 索引形式），依赖编译期 {@code -parameters}
 * 参数（Spring Boot parent 默认开启）。</p>
 * <p>解析器与参数名发现器均为无状态线程安全对象，可全局复用。</p>
 *
 * <p>
 * 1.单参数 —— 最常用
 *
 * @RedisLock(key = "'order:' + #orderId", waitTime = 3)
 * public void payOrder(Long orderId) {
 * // key = "redis-lock:order:123"(由常量提供)
 * }
 * <p/>
 * <p>
 * 2. 多参数拼接
 * @RedisLock(key = "'order:' + #orderId + ':user:' + #userId")
 * public void refund(Long orderId, Long userId) {
 * // key = "order:123:user:456"
 * }
 * <p/>
 * <p>
 * 3. 对象属性 / 方法调用
 * @RedisLock(key = "'order:' + #order.getId()")
 * public void cancel(Order order) {
 * // key = "order:88"
 * }
 * @RedisLock(key = "'user:' + #userRequest.id")
 * public void update(UserUpdateRequest userRequest) { ... }
 * <p>
 * 4. 索引形式(参数名解析不到时兜底)
 * @RedisLock(key = "'order:' + #p0")   // #p0 = 第 1 个参数
 * @RedisLock(key = "'order:' + #a0")   // #a0 同理
 * <p>
 * 5. 三元条件
 * @RedisLock(key = "'order:' + (#type == null ? 'all' : #type)")
 * public void batchHandle(Long orderId, String type) { ... }
 * <p>
 * 6. 与 perUser 配合使用(两者互补)
 * // perUser:自动拼当前登录用户 ID,适合"同一用户串行、不同用户并行"
 * @RedisLock(key = "'user:update'", perUser = true)
 * public void updateMyInfo(...) { ... }
 * // 最终 key = "user:update:123"
 * <p>
 * // SpEL:拼方法参数(如操作的目标对象 ID),适合"同一对象串行"
 * @RedisLock(key = "'goods:' + #goodsId")
 * public void deductStock(Long goodsId) { ... }
 * <p>
 * 7. 限流注解写法一致
 * @RateLimit(key = "'upload:' + #biz", rate = 5, intervalSeconds = 1)
 * public void upload(String biz, ...) { ... }<p/>
 */
@UtilityClass
public class SpelUtils {

    /**
     * SpEL 表达式解析器（无状态，可复用）
     */
    private static final SpelExpressionParser PARSER = new SpelExpressionParser();
    /**
     * 方法参数名发现器（依赖编译期 -parameters，Spring Boot parent 默认开启）
     */
    private static final ParameterNameDiscoverer DISCOVERER = new DefaultParameterNameDiscoverer();
    /**
     * 表达式编译缓存：注解表达式是编译期常量、重复率极高，避免每次调用都重新编译
     */
    private static final Map<String, Expression> EXPRESSION_CACHE = new ConcurrentHashMap<>();

    /**
     * 解析 SpEL 动态 key。
     *
     * @param key       原始 key，不含 {@code #} 时原样返回，避免无谓的表达式解析开销
     * @param joinPoint AOP 切点，提供方法签名与参数值
     * @return 解析后的 key；表达式解析结果为 null 时返回 null，由调用方兜底
     */
    public static String parse(String key, ProceedingJoinPoint joinPoint) {
        if (!isSpelExpression(key)) {
            return key;
        }
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        EvaluationContext context = new MethodBasedEvaluationContext(
                TypedValue.NULL, signature.getMethod(), joinPoint.getArgs(), DISCOVERER);
        // 缓存编译后的表达式，避免每次调用重复解析
        Expression expression = EXPRESSION_CACHE.computeIfAbsent(key, PARSER::parseExpression);
        return expression.getValue(context, String.class);
    }

    /**
     * 判断注解 key 是否应按 SpEL 解析。
     * <p>两种情况进入解析：</p>
     * <ol>
     *   <li>含 {@code #} 的变量引用，如 {@code "'order:' + #orderId"}；</li>
     *   <li>本身就是引号字符串字面量，如 {@code "'uploadFile'"} —— 常量 key 必须写成这种形式：
     *       注解属性在 IDE 中被注入为 SpEL（见 {@code spel-extension.json}），裸标识符会被当成
     *       变量引用而误报「无法解析变量」；按字面量解析后，单引号也不会混进 Redis key。</li>
     * </ol>
     * <p>其余情况（纯文本）原样返回。</p>
     */
    private static boolean isSpelExpression(String key) {
        if (StringUtils.isBlank(key)) {
            return false;
        }
        return key.contains("#") || key.contains("'");
    }
}
