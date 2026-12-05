package cn.csl.trigger.http.interceptor;

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import cn.csl.domain.user.adapter.repository.UserRepository;
import cn.csl.domain.user.model.entity.User;
import cn.csl.trigger.http.context.UserContext;
import cn.csl.types.constant.UserConstant;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.BusinessException;
import cn.csl.types.exception.ThrowUtils;
import cn.csl.types.utils.HttpServletUtils;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

/**
 * Sa-Token 请求拦截器。
 * <p>集中处理：登录校验、当前登录用户上下文装配、管理员接口的权限校验。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SaTokenInterceptor {

    /**
     * 仅管理员（admin / super_admin）可访问的用户管理接口。
     */
    private static final String[] USER_ADMIN_PATHS = {
            "/user/add",
            "/user/update",
            "/user/delete",
            "/user/get/vo",
            "/user/list/page/vo",
            "/user/stats",
            "/user/is_disable",
            "/user/admin/**",
    };

    private final UserRepository userRepository;

    @Bean
    public SaInterceptor saInterceptor() {
        return new SaInterceptor(handle -> {
            // 1. 放行 OPTIONS 预检请求
            if ("OPTIONS".equalsIgnoreCase(SaHolder.getRequest().getMethod())) {
                return;
            }
            // 2. 登录校验，未登录统一转为业务异常
            try {
                StpUtil.checkLogin();
            } catch (Exception e) {
                HttpServletRequest currentRequest = HttpServletUtils.getCurrentRequest();
                String requestURI = currentRequest == null ? "" : currentRequest.getRequestURI();
                log.error("本次请求地址被拦截：{}，错误信息：{}", requestURI, e.getMessage(), e);
                throw new BusinessException(ResponseCode.NOT_LOGIN_ERROR, e.getMessage());
            }
            // 3. 装配当前登录用户上下文
            Object loginId = StpUtil.getLoginId();
            ThrowUtils.throwIf(loginId == null, ResponseCode.NOT_LOGIN_ERROR);

            User user = userRepository.findById(Long.parseLong(loginId.toString()));
            ThrowUtils.throwIf(user == null, ResponseCode.NOT_LOGIN_ERROR);
            ThrowUtils.throwIf(user.isBanned(), ResponseCode.DISABLE_ACCOUNT_ERROR);
            UserContext.setUser(user);

            // 4. 管理员接口角色校验（super_admin 隐式拥有 admin 角色，由 StpInterfaceImpl 提供）
            SaRouter.match(USER_ADMIN_PATHS)
                    .check(r -> StpUtil.checkRoleOr(UserConstant.ADMIN_ROLE, UserConstant.SUPER_ADMIN_ROLE));
        }) {
            /**
             * SSE 等异步接口的异步分发阶段没有 Sa-Token 的 ThreadLocal 上下文，
             * 鉴权已在首次 REQUEST 阶段完成，这里直接放行。
             */
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
                    throws Exception {
                if (DispatcherType.ASYNC == request.getDispatcherType()) {
                    return true;
                }
                return super.preHandle(request, response, handler);
            }
        };
    }
}
