package cn.csl.trigger.http.satoken;

import cn.dev33.satoken.stp.StpInterface;
import cn.csl.domain.user.adapter.repository.UserRepository;
import cn.csl.domain.user.model.entity.User;
import cn.csl.types.constant.UserConstant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * Sa-Token 角色数据源。
 * <p>{@code SaTokenInterceptor} 的管理员接口校验依赖这里返回的角色集合。</p>
 */
@Component
@RequiredArgsConstructor
public class StpInterfaceImpl implements StpInterface {

    private final UserRepository userRepository;

    /**
     * 权限码集合（当前未使用）
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return Collections.emptyList();
    }

    /**
     * 角色标识集合。超级管理员隐式拥有管理员角色。
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        User user = userRepository.findById(Long.parseLong(loginId.toString()));
        if (user == null || user.getRole() == null) {
            return Collections.emptyList();
        }
        return switch (user.getRole()) {
            case SUPER_ADMIN -> List.of(UserConstant.SUPER_ADMIN_ROLE, UserConstant.ADMIN_ROLE);
            case ADMIN -> List.of(UserConstant.ADMIN_ROLE);
            case VIP -> List.of(UserConstant.VIP_ROLE);
            case USER -> List.of(UserConstant.DEFAULT_ROLE);
        };
    }
}
