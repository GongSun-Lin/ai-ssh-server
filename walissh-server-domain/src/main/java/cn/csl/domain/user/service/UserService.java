package cn.csl.domain.user.service;

import cn.csl.domain.user.model.entity.User;
import cn.csl.domain.user.model.valobj.UserAddCmd;
import cn.csl.domain.user.model.valobj.UserLoginCmd;
import cn.csl.domain.user.model.valobj.UserQuery;
import cn.csl.domain.user.model.valobj.UserRegisterCmd;
import cn.csl.domain.user.model.valobj.UserResetPasswordCmd;
import cn.csl.domain.user.model.valobj.UserStats;
import cn.csl.domain.user.model.valobj.UserUpdateCmd;
import cn.csl.domain.user.model.valobj.UserUpdateMyCmd;
import cn.csl.types.common.PageResult;

import java.util.List;

/**
 * 用户领域服务
 */
public interface UserService {

    /**
     * 用户注册
     *
     * @param cmd       注册命令
     * @param sessionId 会话 id（用于校验验证码）
     * @return 新用户 id
     */
    long userRegister(UserRegisterCmd cmd, String sessionId);

    /**
     * 用户登录
     *
     * @param cmd        登录命令
     * @param sessionId  会话 id（用于校验验证码）
     * @param deviceType 设备类型
     * @param ip         客户端 ip
     * @return 登录用户
     */
    User userLogin(UserLoginCmd cmd, String sessionId, String deviceType, String ip);

    /**
     * 用户注销
     */
    boolean userLogout();

    /**
     * 管理员创建用户
     *
     * @param cmd      创建命令
     * @param operator 当前操作人
     * @return 新用户 id
     */
    Long addUser(UserAddCmd cmd, User operator);

    /**
     * 用户统计（总数 / 正常 / 已封禁）
     */
    UserStats getUserStats();

    /**
     * 分页查询用户
     */
    PageResult<User> listUserByPage(UserQuery query);

    /**
     * 用户重置密码
     *
     * @param cmd      重置密码命令
     * @param operator 当前登录用户
     */
    boolean resetPassword(UserResetPasswordCmd cmd, User operator);

    /**
     * 管理员重置指定用户密码
     *
     * @param userId   目标用户 id
     * @param operator 当前操作人
     */
    boolean adminResetPassword(long userId, User operator);

    /**
     * 管理员修改用户信息
     *
     * @param cmd      修改命令
     * @param operator 当前操作人
     */
    boolean updateUser(UserUpdateCmd cmd, User operator);

    /**
     * 用户修改个人信息
     *
     * @param cmd      修改命令
     * @param operator 当前登录用户
     */
    boolean updateMyInfo(UserUpdateMyCmd cmd, User operator);

    /**
     * 禁用 / 启用用户
     *
     * @param id       目标用户 id
     * @param operator 当前操作人
     */
    boolean disableUser(Long id, User operator);

    /**
     * 用户签到
     */
    boolean addUserSignIn(long userId);

    /**
     * 获取用户某年的签到记录
     */
    List<Integer> getUserSignInRecordList(long userId, Integer year);

    /**
     * 根据 id 获取用户
     */
    User getUserById(Long id);

    /**
     * 根据 id 删除用户（逻辑删除）
     */
    boolean removeUserById(Long id, User operator);
}
