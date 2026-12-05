package cn.csl.domain.user.service.impl;

import cn.csl.domain.common.adapter.port.FileStoragePort;
import cn.csl.domain.user.adapter.port.CaptchaPort;
import cn.csl.domain.user.adapter.port.LoginAttemptPort;
import cn.csl.domain.user.adapter.port.LoginStatePort;
import cn.csl.domain.user.adapter.port.SignInPort;
import cn.csl.domain.user.adapter.repository.UserRepository;
import cn.csl.domain.user.model.entity.User;
import cn.csl.domain.user.model.valobj.*;
import cn.csl.domain.user.service.UserService;
import cn.csl.types.common.PageResult;
import cn.csl.types.constant.CommonConstant;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.enums.user.UserRoleEnum;
import cn.csl.types.enums.user.UserStatusEnum;
import cn.csl.types.exception.BusinessException;
import cn.csl.types.exception.ThrowUtils;
import cn.csl.types.utils.PasswordUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 用户领域服务实现。
 * <p>只做业务编排：持久化通过 {@link UserRepository}，登录态 / 验证码 / 签到 / 文件存储等技术能力通过端口调用。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final LoginStatePort loginStatePort;
    private final CaptchaPort captchaPort;
    private final LoginAttemptPort loginAttemptPort;
    private final SignInPort signInPort;
    private final FileStoragePort fileStoragePort;

    /**
     * @param cmd       注册命令
     * @param sessionId 会话 id（用于校验验证码）
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public long userRegister(UserRegisterCmd cmd, String sessionId) {
        ThrowUtils.throwIf(cmd == null, ResponseCode.PARAMS_ERROR, "参数为空");
        String account = cmd.getAccount();
        String password = cmd.getPassword();
        String checkPassword = cmd.getCheckPassword();
        ThrowUtils.throwIf(StringUtils.isAnyBlank(account, password, checkPassword), ResponseCode.PARAMS_ERROR, "参数为空!");
        ThrowUtils.throwIf(StringUtils.isBlank(cmd.getCaptcha()), ResponseCode.PARAMS_ERROR, "验证码为空!");
        ThrowUtils.throwIf(account.length() < 4 || account.length() > 20, ResponseCode.PARAMS_ERROR, "用户账号过短！或过长！");
        ThrowUtils.throwIf(password.length() < 8 || checkPassword.length() < 8, ResponseCode.PARAMS_ERROR, "用户密码过短！");
        ThrowUtils.throwIf(password.length() > 32 || checkPassword.length() > 32, ResponseCode.PARAMS_ERROR, "用户密码过长！");
        ThrowUtils.throwIf(!password.equals(checkPassword), ResponseCode.PARAMS_ERROR, "两次输入的密码不一致!");

        // 校验验证码
        captchaPort.verify(sessionId, cmd.getCaptcha());
        // 账号不能重复
        ThrowUtils.throwIf(userRepository.existsByAccount(account), ResponseCode.PARAMS_ERROR, "账号重复!");

        User user = User.newUser(account, PasswordUtils.encode(password));
        Long userId = userRepository.save(user);
        ThrowUtils.throwIf(userId == null, ResponseCode.SYSTEM_ERROR, "注册失败，数据库错误!");
        return userId;
    }

    /**
     * @param cmd        登录命令
     * @param sessionId  会话 id（用于校验验证码）
     * @param deviceType 设备类型
     * @param ip         客户端 ip
     * @return
     */
    @Override
    public User userLogin(UserLoginCmd cmd, String sessionId, String deviceType, String ip) {
        ThrowUtils.throwIf(cmd == null, ResponseCode.PARAMS_ERROR, "参数为空");
        String account = cmd.getAccount();
        String password = cmd.getPassword();
        ThrowUtils.throwIf(StringUtils.isAnyBlank(account, password), ResponseCode.PARAMS_ERROR, "参数为空!");
        ThrowUtils.throwIf(StringUtils.isBlank(cmd.getCaptcha()), ResponseCode.PARAMS_ERROR, "验证码为空!");
        ThrowUtils.throwIf(account.length() < 4, ResponseCode.PARAMS_ERROR, "用户账号过短!");
        ThrowUtils.throwIf(password.length() < 8, ResponseCode.PARAMS_ERROR, "密码错误!");

        // 校验验证码
        captchaPort.verify(sessionId, cmd.getCaptcha());
        // 校验账号是否被锁定
        loginAttemptPort.checkLocked(account);

        // 用户不存在时也空转一次哈希校验，避免响应耗时差异暴露账号是否已注册
        User user = userRepository.findByAccount(account);
        String storedHash = user == null ? PasswordUtils.DUMMY_HASH : user.getPassword();
        boolean matched = user != null && PasswordUtils.matches(password, storedHash);
        if (!matched) {
            loginAttemptPort.recordFailure(account);
            log.warn("user login failed, account={}", account);
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "用户不存在或密码错误!");
        }

        // 判断是否禁用账号
        ThrowUtils.throwIf(user.isBanned(), ResponseCode.DISABLE_ACCOUNT_ERROR, "账号已被封禁!");

        // 记录登录态
        loginStatePort.login(user.getId(), deviceType);

        // 更新最后登录 ip 和时间
        user.recordLogin(ip, LocalDateTime.now());
        userRepository.updateLoginInfo(user);

        // 登录成功，清除失败计数与锁定标记
        loginAttemptPort.clear(account);
        return user;
    }

    /**
     * 用户退出登录。
     */
    @Override
    public boolean userLogout() {
        loginStatePort.logout();
        return true;
    }

    /**
     * @param cmd      创建命令
     * @param operator 当前操作人
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addUser(UserAddCmd cmd, User operator) {
        ThrowUtils.throwIf(operator == null, ResponseCode.NOT_LOGIN_ERROR);
        ThrowUtils.throwIf(cmd == null, ResponseCode.PARAMS_ERROR, "参数为空");

        UserRoleEnum role = cmd.getRole();
        ThrowUtils.throwIf(UserRoleEnum.SUPER_ADMIN == role, ResponseCode.NO_AUTH_ERROR, "无权限创建超级管理员账号！");
        ThrowUtils.throwIf(UserRoleEnum.ADMIN == role && !operator.isSuperAdmin(),
                ResponseCode.NO_AUTH_ERROR, "无权限创建管理员账号！");

        User user = User.builder()
                .userName(cmd.getUserName())
                .account(cmd.getAccount())
                .avatar(cmd.getAvatar())
                .role(role == null ? UserRoleEnum.USER : role)
                .status(UserStatusEnum.NORMAL)
                .tags(cmd.getTagList())
                .password(PasswordUtils.encode(CommonConstant.DEFAULT_PASSWORD))
                .build();

        Long userId = userRepository.save(user);
        ThrowUtils.throwIf(userId == null, ResponseCode.OPERATION_ERROR);
        return userId;
    }

    /**
     * 获取用户统计信息。
     */
    @Override
    public UserStats getUserStats() {
        UserStats stats = userRepository.stats();
        return stats == null ? UserStats.empty() : stats;
    }

    /**
     * 分页查询用户
     *
     * @param query 查询条件
     * @return
     */
    @Override
    public PageResult<User> listUserByPage(UserQuery query) {
        return userRepository.page(query);
    }

    /**
     * @param cmd      重置密码命令
     * @param operator 当前登录用户
     * @return
     */
    @Override
    public boolean resetPassword(UserResetPasswordCmd cmd, User operator) {
        ThrowUtils.throwIf(operator == null, ResponseCode.NOT_LOGIN_ERROR);
        ThrowUtils.throwIf(cmd == null, ResponseCode.PARAMS_ERROR, "参数为空");

        ThrowUtils.throwIf(!StringUtils.equals(cmd.getCheckPassword(), cmd.getNewPassword()),
                ResponseCode.PARAMS_ERROR, "两次密码不一致");
        ThrowUtils.throwIf(StringUtils.equals(cmd.getNewPassword(), cmd.getOldPassword()),
                ResponseCode.PARAMS_ERROR, "新密码不能与旧密码相同");
        ThrowUtils.throwIf(!PasswordUtils.matches(cmd.getOldPassword(), operator.getPassword()),
                ResponseCode.PARAMS_ERROR, "旧密码错误");

        User update = User.builder()
                .id(operator.getId())
                .password(PasswordUtils.encode(cmd.getNewPassword()))
                .build();
        ThrowUtils.throwIf(!userRepository.update(update), ResponseCode.OPERATION_ERROR, "重置密码失败");

        // 密码变更后强制重新登录
        loginStatePort.logout();
        return true;
    }

    /**
     * 管理员重置用户密码。
     *
     * @param userId   目标用户 id
     * @param operator 当前操作人
     * @return
     */
    @Override
    public boolean adminResetPassword(long userId, User operator) {
        ThrowUtils.throwIf(operator == null, ResponseCode.NOT_LOGIN_ERROR);

        User target = userRepository.findById(userId);
        ThrowUtils.throwIf(target == null, ResponseCode.NOT_FOUND_ERROR);

        // 只有超级管理员才能重置管理员账号密码
        ThrowUtils.throwIf(target.isAdmin() && !operator.isSuperAdmin(),
                ResponseCode.NO_AUTH_ERROR, "无权重置该用户密码！");

        User update = User.builder()
                .id(userId)
                .password(PasswordUtils.encode(CommonConstant.DEFAULT_PASSWORD))
                .build();
        ThrowUtils.throwIf(!userRepository.update(update), ResponseCode.OPERATION_ERROR, "重置密码失败！");
        return true;
    }

    /**
     * 修改用户信息。
     *
     * @param cmd      修改命令
     * @param operator 当前操作人
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateUser(UserUpdateCmd cmd, User operator) {
        ThrowUtils.throwIf(operator == null, ResponseCode.NOT_LOGIN_ERROR);
        ThrowUtils.throwIf(cmd == null || cmd.getId() == null, ResponseCode.PARAMS_ERROR);
        ThrowUtils.throwIf(!operator.isAdmin(), ResponseCode.NO_AUTH_ERROR);

        User dbUser = userRepository.findById(cmd.getId());
        ThrowUtils.throwIf(dbUser == null, ResponseCode.NOT_FOUND_ERROR);

        boolean isSelf = Objects.equals(operator.getId(), dbUser.getId());
        UserRoleEnum updateRole = cmd.getRole();

        // 目标为管理员时，只有超级管理员可以操作
        ThrowUtils.throwIf(!isSelf && dbUser.isAdmin() && !operator.isSuperAdmin(),
                ResponseCode.NO_AUTH_ERROR, "无权修改该用户信息！");
        // 只有超级管理员可以授予管理员角色（防止普通管理员提权）
        ThrowUtils.throwIf(UserRoleEnum.ADMIN == updateRole && !operator.isSuperAdmin(),
                ResponseCode.NO_AUTH_ERROR, "只有超级管理员可以授予管理员角色！");
        // 超级管理员只有一个不可以被修改
        ThrowUtils.throwIf(UserRoleEnum.SUPER_ADMIN == updateRole,
                ResponseCode.NO_AUTH_ERROR, "禁止新增超级管理员角色!");

        // 二次防止超级管理员角色被修改；本人不能修改自己的角色
        if (dbUser.isSuperAdmin() || (updateRole != null && isSelf)) {
            updateRole = null;
        }

        User update = User.builder()
                .id(dbUser.getId())
                .userName(cmd.getUserName())
                .avatar(cmd.getAvatar())
                .profile(cmd.getProfile())
                .role(updateRole)
                .gender(cmd.getGender())
                .phone(cmd.getPhone())
                .email(cmd.getEmail())
                .tags(cmd.getTagList())
                .build();

        // 只有更新头像时，才需要查询并删除旧头像
        String oldAvatar = StringUtils.isNotBlank(cmd.getAvatar())
                ? userRepository.findAvatarById(dbUser.getId())
                : null;

        ThrowUtils.throwIf(!userRepository.update(update), ResponseCode.OPERATION_ERROR, "修改用户信息失败");

        // 只有更新成功才删除旧头像，避免一直占用空间
        if (StringUtils.isNotBlank(oldAvatar)) {
            fileStoragePort.delete(oldAvatar);
        }
        return true;
    }

    /**
     * 修改当前登录用户信息。
     *
     * @param cmd      修改命令
     * @param operator 当前登录用户
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateMyInfo(UserUpdateMyCmd cmd, User operator) {
        ThrowUtils.throwIf(operator == null, ResponseCode.NOT_LOGIN_ERROR);
        ThrowUtils.throwIf(cmd == null, ResponseCode.PARAMS_ERROR, "参数为空！");

        LocalDateTime now = LocalDateTime.now();
        User update = User.builder()
                .id(operator.getId())
                .userName(cmd.getUserName())
                .avatar(cmd.getAvatar())
                .profile(cmd.getProfile())
                .gender(cmd.getGender())
                .phone(cmd.getPhone())
                .email(cmd.getEmail())
                .tags(cmd.getTagList())
                .editTime(now)
                .updateTime(now)
                .build();

        String oldAvatar = StringUtils.isNotBlank(cmd.getAvatar())
                ? userRepository.findAvatarById(operator.getId())
                : null;

        ThrowUtils.throwIf(!userRepository.update(update), ResponseCode.OPERATION_ERROR);

        if (StringUtils.isNotBlank(oldAvatar)) {
            fileStoragePort.delete(oldAvatar);
        }
        return true;
    }

    /**
     * 禁用 / 启用用户。
     * @param id       目标用户 id
     * @param operator 当前操作人
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disableUser(Long id, User operator) {
        ThrowUtils.throwIf(id == null, ResponseCode.PARAMS_ERROR);
        ThrowUtils.throwIf(operator == null, ResponseCode.NOT_LOGIN_ERROR);

        User user = userRepository.findById(id);
        ThrowUtils.throwIf(user == null, ResponseCode.NOT_FOUND_ERROR);

        // 校验操作权限（不能禁用自己、不能禁用超管、普通管理员不能操作管理员）
        user.assertCanBeDisabledBy(operator);
        user.toggleStatus();

        User update = User.builder()
                .id(user.getId())
                .status(user.getStatus())
                .build();
        ThrowUtils.throwIf(!userRepository.update(update), ResponseCode.OPERATION_ERROR, "禁用/启用用户失败！");
        return true;
    }

    /**
     * 用户签到。
     * @param userId
     * @return
     */
    @Override
    public boolean addUserSignIn(long userId) {
        ThrowUtils.throwIf(userId <= 0, ResponseCode.PARAMS_ERROR);
        return signInPort.signIn(userId);
    }

    /**
     * 获取用户某年的签到记录。
     *
     * @param userId
     * @param year
     * @return
     */
    @Override
    public List<Integer> getUserSignInRecordList(long userId, Integer year) {
        ThrowUtils.throwIf(userId <= 0, ResponseCode.PARAMS_ERROR);
        return signInPort.records(userId, year);
    }

    /**
     * 根据 id 获取用户。
     *
     * @param id
     * @return
     */
    @Override
    public User getUserById(Long id) {
        ThrowUtils.throwIf(id == null, ResponseCode.PARAMS_ERROR);
        return userRepository.findById(id);
    }

    /**
     * 根据 id 删除用户。
     * @param id
     * @return
     */
    @Override
    public boolean removeUserById(Long id, User operator) {
        ThrowUtils.throwIf(id == null, ResponseCode.PARAMS_ERROR);
        User deletedUser = userRepository.findById(id);
        ThrowUtils.throwIf(deletedUser == null, ResponseCode.NOT_FOUND_ERROR, "用户不存在");
        // 目标为 ADMIN 或 SUPER_ADMIN 时，操作人必须是 SUPER_ADMIN
        ThrowUtils.throwIf(deletedUser.isAdmin() && !operator.isSuperAdmin(), ResponseCode.NO_AUTH_ERROR);
        // 最高管理员角色不能删除
        ThrowUtils.throwIf(deletedUser.isSuperAdmin(), ResponseCode.FORBIDDEN_ERROR, "不能删除超级管理员");
        return userRepository.removeById(id);
    }
}
