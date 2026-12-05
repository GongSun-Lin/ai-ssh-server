package cn.csl.trigger.http.aop;

import cn.csl.domain.common.adapter.port.CrawlerGuardPort;
import cn.csl.domain.user.adapter.port.LoginStatePort;
import cn.csl.domain.user.adapter.repository.UserRepository;
import cn.csl.domain.user.model.entity.User;
import cn.csl.trigger.http.context.UserContext;
import cn.csl.types.annotation.CrawlerDetect;
import cn.csl.types.constant.RedisConstant;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.enums.user.UserRoleEnum;
import cn.csl.types.enums.user.UserStatusEnum;
import cn.csl.types.exception.BusinessException;
import cn.csl.types.utils.HttpServletUtils;
import cn.csl.types.utils.NetUtils;
import cn.csl.types.utils.SpelUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 反爬虫检测切面。
 * <p>在目标方法执行前按用户/IP 维度计数，恰好达到告警阈值时抛一次告警，
 * 超过封禁阈值时踢下线 + <b>临时封禁</b>；累计触发次数达标才升级为<b>永久封号</b>。</p>
 * <p>Redis 计数、临时封禁等技术操作通过 {@link CrawlerGuardPort} 完成；
 * 永久封号通过领域仓储 {@link UserRepository} 完成。</p>
 */
@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE + 8) // 先于限流(+9)与锁(+10)执行：最严厉的拦截最外层
public class CrawlerDetectAspect {

    /**
     * 「累计触发临时封禁」的观察窗口。
     * <p>这是一项<b>策略</b>而非每个调用点的调优参数，故写成常量而不是注解属性 ——
     * 它的作用是让偶发误伤随时间自然清零，只有持续违规才会累积到永久封号。</p>
     */
    private static final Duration BAN_STRIKES_TTL = Duration.ofDays(7);

    private final CrawlerGuardPort crawlerGuardPort;
    private final LoginStatePort loginStatePort;
    private final UserRepository userRepository;

    @Around("@annotation(crawlerDetect)")
    public Object doInterceptor(ProceedingJoinPoint joinPoint, CrawlerDetect crawlerDetect) throws Throwable {
        // 1. 管理员豁免
        User user = UserContext.getUser();
        if (crawlerDetect.adminExempt() && user != null
                && (UserRoleEnum.ADMIN.equals(user.getRole()) || UserRoleEnum.SUPER_ADMIN.equals(user.getRole()))) {
            return joinPoint.proceed();
        }

        Long userId = UserContext.getUserId();

        // 2. 临时封禁拦截：处于封禁期内直接拒绝，且刻意不计数
        if (userId != null && crawlerGuardPort.isTempBanned(userId)) {
            throw new BusinessException(ResponseCode.CRAWLER_BAN, crawlerDetect.banMessage());
        }

        // 3. 构建计数 key（前缀 + baseKey + [userId] + [ip]）并计数
        String key = buildKey(joinPoint, crawlerDetect);
        long count = crawlerGuardPort.incrementCounter(key,
                (int) crawlerDetect.window(), crawlerDetect.timeUnit(), crawlerDetect.expireSeconds());

        // 4. 超过阈值 → 先临时封禁（可逆），累计触发次数达标才升级为永久封号（不可逆）
        if (count > crawlerDetect.banCount()) {
            if (userId != null) {
                handleBan(userId, crawlerDetect);
            }
            log.warn("反爬虫封禁 key={}, count={}, banCount={}", key, count, crawlerDetect.banCount());
            throw new BusinessException(ResponseCode.CRAWLER_BAN, crawlerDetect.banMessage());
        }

        // 5. 告警：恰好第 N 次提醒一次（精确匹配，避免封禁阈值前反复打断用户）
        if (count == crawlerDetect.warningCount()) {
            log.warn("反爬虫告警 key={}, count={}, warningCount={}", key, count, crawlerDetect.warningCount());
            throw new BusinessException(ResponseCode.CRAWLER_WARN, crawlerDetect.warningMessage());
        }

        return joinPoint.proceed();
    }

    /**
     * 两段式处罚：
     * <ol>
     *   <li><b>第一段（可逆）</b>：临时封禁 {@code tempBanTime}，到期自动解除，<b>不写库</b>。</li>
     *   <li><b>第二段（不可逆）</b>：累计触发次数达到 {@code permanentBanThreshold}
     *       才置为封禁状态（status = banned）。阈值为 {@code 0} 表示永不自动永久封号。</li>
     * </ol>
     */
    private void handleBan(Long userId, CrawlerDetect crawlerDetect) {
        // 第一段：临时封禁 + 踢下线
        crawlerGuardPort.tempBan(userId, crawlerDetect.tempBanTime(), crawlerDetect.tempBanTimeUnit());
        loginStatePort.kickout(userId);

        long strikes = crawlerGuardPort.recordBanStrike(userId, BAN_STRIKES_TTL);
        long threshold = crawlerDetect.permanentBanThreshold();

        if (threshold <= 0 || strikes < threshold) {
            // threshold <= 0 表示明确关闭永久封号；否则是还没累积够
            log.warn("反爬虫临时封禁 userId={}, {} {} 后自动解除, 累计触发 {}/{} 次",
                    userId, crawlerDetect.tempBanTime(), crawlerDetect.tempBanTimeUnit(),
                    strikes, threshold <= 0 ? -1 : threshold);
            return;
        }

        // 管理员账号只做临时封禁，不参与永久封号
        User target = userRepository.findById(userId);
        if (target != null && (UserRoleEnum.SUPER_ADMIN.equals(target.getRole())
                || UserRoleEnum.ADMIN.equals(target.getRole()))) {
            log.warn("反爬虫跳过管理员永久封号 userId={}, role={}", userId, target.getRole());
            return;
        }

        // 第二段：永久封号（不可逆，需人工解封）
        User updateUser = User.builder()
                .id(userId)
                .status(UserStatusEnum.BANNED)
                .build();
        userRepository.update(updateUser);
        log.error("反爬虫永久封号 userId={}, 累计触发 {} 次（阈值 {}）—— 该处罚不可逆，需人工解封",
                userId, strikes, threshold);
    }

    /**
     * 构建计数 key：{@code keyPrefix}{baseKey}[:user:{userId}][:ip:{ip}]}。
     * <p>baseKey 取自 {@link CrawlerDetect#key()}（支持 SpEL），为空时兜底为「类全限定名.方法名」。
     * 它保证不同接口的计数器天然隔离。</p>
     */
    private String buildKey(ProceedingJoinPoint joinPoint, CrawlerDetect crawlerDetect) {
        // 基础 key：注解指定值（支持 SpEL 动态解析）或默认「类全限定名.方法名」
        String baseKey = SpelUtils.parse(crawlerDetect.key(), joinPoint);
        if (StringUtils.isBlank(baseKey)) {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            baseKey = signature.getDeclaringTypeName() + "." + signature.getName();
        }

        StringBuilder key = new StringBuilder(RedisConstant.CRAWLER_KEY_PREFIX).append(baseKey);

        Long userId = crawlerDetect.perUser() ? UserContext.getUserId() : null;

        // IP 维度：显式开启 perIp 时总是拼接；此外 perUser 已开启但拿不到用户（匿名流量）时
        // 也强制拼 IP。这里刻意不保留「拼成 anonymous」的降级 —— 那会让全站所有匿名请求共享
        // 同一份配额，一个匿名爬虫就能把所有匿名用户一起拖下水。
        boolean needIp = crawlerDetect.perIp() || (crawlerDetect.perUser() && userId == null);
        String ip = needIp ? resolveClientIp() : null;

        boolean dimensionApplied = false;
        if (userId != null) {
            key.append(":user:").append(userId);
            dimensionApplied = true;
        }
        if (StringUtils.isNotBlank(ip)) {
            key.append(":ip:").append(ip);
            dimensionApplied = true;
        }
        if (!dimensionApplied) {
            // 一个维度都没拼上：要么是显式要求不带维度（perUser=perIp=false），
            // 要么是需要 IP 却取不到（非 Web 上下文）。兜底 :all 让这件事在 key 里可见。
            key.append(":all");
            if (needIp) {
                log.warn("需要 IP 维度但取不到客户端 IP（非 Web 上下文？），计数退化为全局，key={}", key);
            }
        }
        return key.toString();
    }

    /**
     * 取当前请求的客户端 IP
     *
     * @return IP；非 Web 上下文（定时任务、MQ 消费等）返回 {@code null}
     */
    private String resolveClientIp() {
        HttpServletRequest request = HttpServletUtils.getCurrentRequest();
        return request == null ? null : NetUtils.getIpAddress(request);
    }
}
