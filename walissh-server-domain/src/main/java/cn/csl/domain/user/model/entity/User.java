package cn.csl.domain.user.model.entity;

import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.enums.user.UserGenderEnum;
import cn.csl.types.enums.user.UserRoleEnum;
import cn.csl.types.enums.user.UserStatusEnum;
import cn.csl.types.exception.BusinessException;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户领域实体
 */
@Getter
@Builder(toBuilder = true)
public class User {

    /**
     * id
     */
    private Long id;
    /**
     * 用户账号
     */
    private String account;
    /**
     * 用户密码（已加密）
     */
    private String password;
    /**
     * 用户昵称
     */
    private String userName;
    /**
     * 用户头像
     */
    private String avatar;
    /**
     * 性别
     */
    private UserGenderEnum gender;
    /**
     * 用户简介
     */
    private String profile;
    /**
     * 标签列表（持久化时由仓储转换成 JSON 字符串）
     */
    private List<String> tags;
    /**
     * 用户手机号
     */
    private String phone;
    /**
     * 用户邮箱
     */
    private String email;
    /**
     * 用户角色
     */
    private UserRoleEnum role;
    /**
     * 用户状态
     */
    private UserStatusEnum status;
    /**
     * 创建时间
     */
    private LocalDateTime createTime;
    /**
     * 编辑时间：用户自己编辑信息更新的时间
     */
    private LocalDateTime editTime;
    /**
     * 更新时间：当前记录发生任何变化更改数据库信息的时间
     */
    private LocalDateTime updateTime;
    /**
     * 最后登录时间
     */
    private LocalDateTime lastLoginTime;
    /**
     * 最后登录 ip
     */
    private String lastLoginIp;

    /**
     * 注册时创建用户：默认角色为普通用户，状态为正常。
     */
    public static User newUser(String account, String encodedPassword) {
        return User.builder()
                .account(account)
                .password(encodedPassword)
                .role(UserRoleEnum.USER)
                .status(UserStatusEnum.NORMAL)
                .build();
    }

    /**
     * 是否是超级管理员
     */
    public boolean isSuperAdmin() {
        return UserRoleEnum.SUPER_ADMIN == role;
    }

    /**
     * 是否是管理员（包含超级管理员）
     */
    public boolean isAdmin() {
        return UserRoleEnum.ADMIN == role || isSuperAdmin();
    }

    /**
     * 是否被封禁
     */
    public boolean isBanned() {
        return UserStatusEnum.BANNED == status;
    }

    /**
     * 是否是会员
     */
    public boolean isVIP() {
        return UserRoleEnum.VIP == role;
    }

    /**
     * 是否是管理员或会员
     */
    public boolean isAdminOrVIP() {
        return isAdmin() || isVIP();
    }

    /**
     * 断言目标用户是否可以被当前操作人禁用/启用。
     */
    public void assertCanBeDisabledBy(User operator) {
        // 不能禁用自己
        if (this.id != null && this.id.equals(operator.getId())) {
            throw new BusinessException(ResponseCode.FORBIDDEN_ERROR, "不能禁用自己!");
        }
        // 超级管理员不能被禁用
        if (isSuperAdmin()) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "不得禁用最高管理员!");
        }
        // 普通管理员不能操作其他管理员账号
        if (isAdmin() && !operator.isSuperAdmin()) {
            throw new BusinessException(ResponseCode.NO_AUTH_ERROR, "无权限操作管理员账号！");
        }
    }

    /**
     * 切换禁用/启用状态。
     */
    public void toggleStatus() {
        this.status = isBanned() ? UserStatusEnum.NORMAL : UserStatusEnum.BANNED;
    }

    /**
     * 修改密码（传入的必须是加密后的密码）。
     */
    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }

    /**
     * 记录登录信息。
     */
    public void recordLogin(String ip, LocalDateTime now) {
        this.lastLoginIp = ip;
        this.lastLoginTime = now;
    }
}
