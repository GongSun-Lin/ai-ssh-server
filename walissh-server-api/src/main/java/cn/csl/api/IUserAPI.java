package cn.csl.api;

import cn.csl.api.dto.request.user.UserAddRequest;
import cn.csl.api.dto.request.user.UserDisableRequest;
import cn.csl.api.dto.request.user.UserQueryRequest;
import cn.csl.api.dto.request.user.UserResetPasswordRequest;
import cn.csl.api.dto.request.user.UserUpdateMyRequest;
import cn.csl.api.dto.request.user.UserUpdateRequest;
import cn.csl.api.dto.response.user.LoginUserVO;
import cn.csl.api.dto.response.user.UserStatsVO;
import cn.csl.api.dto.response.user.UserVO;
import cn.csl.api.response.BaseResponse;
import cn.csl.types.common.DeleteRequest;
import cn.csl.types.common.PageResult;

import java.util.List;

/**
 * 用户 API 契约。
 * <p>只定义 HTTP 接口的方法签名，具体映射注解、参数校验与业务调用由 trigger 的
 * {@code UserController} 提供。</p>
 */
public interface IUserAPI {

    // region 登录相关

    /**
     * 用户注销
     */
    BaseResponse<Boolean> userLogout();

    /**
     * 获取当前登录用户
     */
    BaseResponse<LoginUserVO> getLoginUser();

    // endregion

    // region 增删改查

    /**
     * 创建用户
     */
    BaseResponse<Long> addUser(UserAddRequest userAddRequest);

    /**
     * 重置用户密码
     */
    BaseResponse<Boolean> resetPassword(UserResetPasswordRequest userResetPasswordRequest);

    /**
     * 管理员重置用户密码（重置为默认密码）
     */
    BaseResponse<Boolean> adminResetPassword(long userId);

    /**
     * 删除用户
     */
    BaseResponse<Boolean> deleteUser(DeleteRequest deleteRequest);

    /**
     * 更新用户
     */
    BaseResponse<Boolean> updateUser(UserUpdateRequest userUpdateRequest);

    /**
     * 根据 id 获取包装类
     */
    BaseResponse<UserVO> getUserVOById(long id);

    /**
     * 获取用户统计数据（总数 / 正常 / 已封禁）
     */
    BaseResponse<UserStatsVO> getUserStats();

    /**
     * 分页获取用户封装列表
     */
    BaseResponse<PageResult<UserVO>> listUserVOByPage(UserQueryRequest userQueryRequest);

    /**
     * 更新个人信息
     */
    BaseResponse<Boolean> updateMyInfo(UserUpdateMyRequest userUpdateMyRequest);

    /**
     * 启用 / 禁用用户
     */
    BaseResponse<Boolean> isDisable(UserDisableRequest userDisableRequest);

    /**
     * 用户签到
     */
    BaseResponse<Boolean> addUserSignIn();

    /**
     * 获取用户签到记录列表
     */
    BaseResponse<List<Integer>> getUserSignInRecord(Integer year);

    // endregion
}
