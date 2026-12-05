package cn.csl.infrastructure.adapter.port.user;

import cn.dev33.satoken.stp.StpUtil;
import cn.csl.domain.user.adapter.port.LoginStatePort;
import org.springframework.stereotype.Component;

/**
 * 登录态端口实现：基于 sa-token。
 */
@Component
public class LoginStatePortImpl implements LoginStatePort {

    @Override
    public void login(Long userId, String deviceType) {
        StpUtil.login(userId, deviceType);
    }

    @Override
    public void logout() {
        StpUtil.logout();
    }

    @Override
    public void kickout(Long userId) {
        StpUtil.kickout(userId);
    }

    @Override
    public boolean isLogin() {
        return StpUtil.isLogin();
    }

    @Override
    public Long currentUserId() {
        Object loginId = StpUtil.getLoginIdDefaultNull();
        return loginId == null ? null : Long.valueOf(loginId.toString());
    }
}
