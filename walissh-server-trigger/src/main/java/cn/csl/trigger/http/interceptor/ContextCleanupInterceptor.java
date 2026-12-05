package cn.csl.trigger.http.interceptor;

import cn.csl.trigger.http.context.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 上下文清理拦截器：每个请求结束后自动清理 ThreadLocal。
 * <p>实现 {@link Ordered} 并设为最高优先级：preHandle 按 order 升序执行，
 * afterCompletion 逆序执行，因此 HIGHEST_PRECEDENCE 保证清理动作最后执行。</p>
 */
@Slf4j
@Component
public class ContextCleanupInterceptor implements HandlerInterceptor, Ordered {

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
