package cn.csl.trigger.http.controller;

import cn.csl.api.IUserAPI;
import cn.csl.api.dto.request.user.UserAddRequest;
import cn.csl.api.dto.request.user.UserDisableRequest;
import cn.csl.api.dto.request.user.UserLoginRequest;
import cn.csl.api.dto.request.user.UserQueryRequest;
import cn.csl.api.dto.request.user.UserRegisterRequest;
import cn.csl.api.dto.request.user.UserResetPasswordRequest;
import cn.csl.api.dto.request.user.UserUpdateMyRequest;
import cn.csl.api.dto.request.user.UserUpdateRequest;
import cn.csl.api.dto.response.user.LoginUserVO;
import cn.csl.api.dto.response.user.UserStatsVO;
import cn.csl.api.dto.response.user.UserVO;
import cn.csl.domain.user.adapter.port.CaptchaPort;
import cn.csl.domain.user.adapter.port.LoginStatePort;
import cn.csl.domain.user.model.entity.User;
import cn.csl.domain.user.model.valobj.CaptchaResult;
import cn.csl.domain.user.service.UserService;
import cn.csl.trigger.http.context.UserContext;
import cn.csl.trigger.http.converter.UserApiConverter;
import cn.csl.types.annotation.RateLimit;
import cn.csl.types.annotation.RedisLock;
import cn.csl.api.response.BaseResponse;
import cn.csl.types.common.DeleteRequest;
import cn.csl.types.common.PageResult;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.BusinessException;
import cn.csl.types.exception.ThrowUtils;
import cn.csl.types.utils.DeviceUtils;
import cn.csl.types.utils.NetUtils;
import cn.csl.api.response.ResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

/**
 * 用户接口。
 * <p>实现 api 模块的 {@link IUserAPI} 契约；HTTP 映射、校验和调用领域服务都在这里完成。</p>
 */
@RestController
@RequestMapping("/user")
@Slf4j
@RequiredArgsConstructor
@Tag(name = "UserController", description = "用户相关操作")
public class UserController implements IUserAPI {

    private final UserService userService;
    private final UserApiConverter userApiConverter;
    private final CaptchaPort captchaPort;
    private final LoginStatePort loginStatePort;

    // region 登录相关

    /**
     * 用户注册
     */
    @PostMapping("/register")
    @Operation(summary = "用户注册", description = "用户注册接口")
    @RedisLock(key = "'user:register:' + (#userRegisterRequest != null ? #userRegisterRequest.account : 'unknown')", waitTime = 3)
    @RateLimit(key = "'register:' + #userRegisterRequest.account", message = "注册频率过高，请稍后再试！", perIp = true)
    public BaseResponse<Long> userRegister(@RequestBody UserRegisterRequest userRegisterRequest,
                                           HttpServletRequest request) {
        return ResultUtils.success(userService.userRegister(
                userApiConverter.toRegisterCmd(userRegisterRequest),
                request.getSession().getId()));
    }

    /**
     * 用户登录
     */
    @PostMapping("/login")
    @Operation(summary = "用户登录", description = "用户登录接口")
    @RateLimit(key = "'login:' + #userLoginRequest.account", message = "登录频率过高，请稍后再试！", perIp = true)
    public BaseResponse<LoginUserVO> userLogin(@RequestBody UserLoginRequest userLoginRequest,
                                               HttpServletRequest request) {
        String device = DeviceUtils.getRequestDevice(request);
        String ipAddress = NetUtils.getIpAddress(request);
        User user = userService.userLogin(
                userApiConverter.toLoginCmd(userLoginRequest),
                request.getSession().getId(),
                device,
                ipAddress);
        return ResultUtils.success(userApiConverter.toLoginUserVO(user));
    }

    /**
     * 图形验证码
     */
    @GetMapping("/get/captcha")
    @Operation(summary = "获取图形验证码", description = "获取图形验证码接口")
    @RateLimit(key = "'captcha:'+ #request.getSession().getId()", message = "验证码获取频率过高，请稍后再试！")
    public void getCaptcha(HttpServletRequest request, HttpServletResponse response) {
        CaptchaResult captcha = captchaPort.generate(request.getSession().getId());
        try {
            response.setContentType(captcha.getContentType());
            response.setHeader("Pragma", "No-cache");
            response.setHeader("Cache-Control", "no-cache");
            response.setDateHeader("Expires", 0);
            response.getOutputStream().write(captcha.getImageBytes());
            response.flushBuffer();
        } catch (IOException e) {
            throw new BusinessException(ResponseCode.SYSTEM_ERROR, "验证码生成失败");
        }
    }

    /**
     * 用户注销
     */
    @Override
    @PostMapping("/logout")
    @Operation(summary = "用户注销", description = "用户注销接口")
    public BaseResponse<Boolean> userLogout() {
        return ResultUtils.success(userService.userLogout());
    }

    /**
     * 获取当前登录用户
     * <p>该路径在 Sa-Token 拦截器放行列表中，因此通过 LoginStatePort 读取登录 id。</p>
     */
    @Override
    @GetMapping("/get/login")
    @Operation(summary = "获取当前登录用户", description = "获取当前登录用户接口")
    public BaseResponse<LoginUserVO> getLoginUser() {
        Long userId = loginStatePort.currentUserId();
        ThrowUtils.throwIf(userId == null, ResponseCode.NOT_LOGIN_ERROR);
        User user = userService.getUserById(userId);
        ThrowUtils.throwIf(user == null, ResponseCode.NOT_LOGIN_ERROR);
        return ResultUtils.success(userApiConverter.toLoginUserVO(user));
    }

    // endregion

    // region 增删改查

    /**
     * 创建用户
     */
    @Override
    @PostMapping("/add")
    @Operation(summary = "创建用户", description = "创建用户接口")
    public BaseResponse<Long> addUser(@RequestBody UserAddRequest userAddRequest) {
        return ResultUtils.success(userService.addUser(
                userApiConverter.toAddCmd(userAddRequest),
                currentUser()));
    }

    /**
     * 重置用户密码
     */
    @Override
    @PostMapping("/reset_password")
    @Operation(summary = "重置用户密码", description = "重置用户密码接口")
    public BaseResponse<Boolean> resetPassword(@RequestBody UserResetPasswordRequest userResetPasswordRequest) {
        boolean result = userService.resetPassword(
                userApiConverter.toResetPasswordCmd(userResetPasswordRequest),
                currentUser());
        ThrowUtils.throwIf(!result, ResponseCode.OPERATION_ERROR);
        return ResultUtils.success(result);
    }

    /**
     * 管理员重置用户密码（重置为默认密码）
     */
    @Override
    @PostMapping("/admin/reset_password")
    @Operation(summary = "管理员重置用户密码", description = "管理员重置用户密码接口")
    public BaseResponse<Boolean> adminResetPassword(
            @Parameter(description = "重置密码的用户 id", required = true) long userId) {
        ThrowUtils.throwIf(userId <= 0, ResponseCode.PARAMS_ERROR);
        boolean result = userService.adminResetPassword(userId, currentUser());
        ThrowUtils.throwIf(!result, ResponseCode.OPERATION_ERROR);
        return ResultUtils.success(result);
    }

    /**
     * 删除用户
     */
    @Override
    @PostMapping("/delete")
    @Operation(summary = "删除用户", description = "删除用户接口")
    @RateLimit(key = "'deleteUser'", message = "删除用户频率过高，请稍后再试！", rate = 1, adminExempt = false)
    public BaseResponse<Boolean> deleteUser(@RequestBody DeleteRequest deleteRequest) {
        ThrowUtils.throwIf(deleteRequest == null, ResponseCode.PARAMS_ERROR);
        Long deleteRequestId = deleteRequest.getId();
        ThrowUtils.throwIf(deleteRequestId == null || deleteRequestId <= 0, ResponseCode.PARAMS_ERROR);

        User loginUser = currentUser();
        ThrowUtils.throwIf(!loginUser.isAdmin(), ResponseCode.NO_AUTH_ERROR);
        ThrowUtils.throwIf(loginUser.getId().equals(deleteRequestId), ResponseCode.FORBIDDEN_ERROR, "不能删除自己");
        return ResultUtils.success(userService.removeUserById(deleteRequestId, loginUser));
    }

    /**
     * 更新用户
     */
    @Override
    @PostMapping("/update")
    @Operation(summary = "更新用户", description = "更新用户接口")
    public BaseResponse<Boolean> updateUser(@RequestBody UserUpdateRequest userUpdateRequest) {
        ThrowUtils.throwIf(userUpdateRequest == null, ResponseCode.PARAMS_ERROR);
        ThrowUtils.throwIf(userUpdateRequest.getId() == null || userUpdateRequest.getId() <= 0,
                ResponseCode.PARAMS_ERROR);
        boolean result = userService.updateUser(
                userApiConverter.toUpdateCmd(userUpdateRequest),
                currentUser());
        ThrowUtils.throwIf(!result, ResponseCode.OPERATION_ERROR, "修改用户信息失败");
        return ResultUtils.success(result);
    }

    /**
     * 根据 id 获取包装类
     */
    @Override
    @GetMapping("/get/vo")
    @Operation(summary = "根据 id 获取包装类", description = "根据 id 获取包装类接口")
    public BaseResponse<UserVO> getUserVOById(
            @Parameter(description = "用户 id") long id) {
        ThrowUtils.throwIf(id <= 0, ResponseCode.PARAMS_ERROR);
        User user = userService.getUserById(id);
        ThrowUtils.throwIf(user == null, ResponseCode.NOT_FOUND_ERROR);
        return ResultUtils.success(userApiConverter.toUserVO(user));
    }

    /**
     * 获取用户统计数据（总数 / 正常 / 已封禁）
     */
    @Override
    @GetMapping("/stats")
    @Operation(summary = "获取用户统计数据", description = "获取用户总数、正常用户数、已封禁用户数")
    public BaseResponse<UserStatsVO> getUserStats() {
        return ResultUtils.success(userApiConverter.toUserStatsVO(userService.getUserStats()));
    }

    /**
     * 分页获取用户封装列表
     */
    @Override
    @PostMapping("/list/page/vo")
    @Operation(summary = "分页获取用户封装列表", description = "分页获取用户封装列表接口")
    public BaseResponse<PageResult<UserVO>> listUserVOByPage(@RequestBody UserQueryRequest userQueryRequest) {
        ThrowUtils.throwIf(userQueryRequest == null, ResponseCode.PARAMS_ERROR);
        // 限制爬虫
        userQueryRequest.checkCrawlerDetect(20);
        PageResult<User> userPage = userService.listUserByPage(userApiConverter.toQuery(userQueryRequest));
        return ResultUtils.success(userApiConverter.toUserPage(userPage));
    }

    /**
     * 更新个人信息
     */
    @Override
    @PostMapping("/update/my")
    @Operation(summary = "更新个人信息", description = "更新个人信息接口")
    public BaseResponse<Boolean> updateMyInfo(@RequestBody UserUpdateMyRequest userUpdateMyRequest) {
        return ResultUtils.success(userService.updateMyInfo(
                userApiConverter.toUpdateMyCmd(userUpdateMyRequest),
                currentUser()));
    }

    /**
     * 启用 / 禁用用户
     */
    @Override
    @PostMapping("/is_disable")
    @Operation(summary = "启用/禁用用户", description = "启用/禁用用户接口")
    public BaseResponse<Boolean> isDisable(@RequestBody UserDisableRequest userDisableRequest) {
        ThrowUtils.throwIf(userDisableRequest == null, ResponseCode.PARAMS_ERROR);
        ThrowUtils.throwIf(userDisableRequest.getId() == null || userDisableRequest.getId() <= 0,
                ResponseCode.PARAMS_ERROR);
        boolean result = userService.disableUser(userDisableRequest.getId(), currentUser());
        ThrowUtils.throwIf(!result, ResponseCode.OPERATION_ERROR, "禁用用户失败");
        return ResultUtils.success(result);
    }

    /**
     * 用户签到
     */
    @Override
    @PostMapping("/add/sign_in")
    @Operation(summary = "用户签到", description = "用户签到接口")
    public BaseResponse<Boolean> addUserSignIn() {
        Long userId = UserContext.getUserId();
        ThrowUtils.throwIf(userId == null, ResponseCode.NOT_LOGIN_ERROR);
        return ResultUtils.success(userService.addUserSignIn(userId));
    }

    /**
     * 获取用户签到记录列表
     */
    @Override
    @GetMapping("/get/sign_in")
    @Operation(summary = "获取用户签到记录列表", description = "获取用户签到记录列表接口")
    public BaseResponse<List<Integer>> getUserSignInRecord(
            @Parameter(description = "查询年份", required = true) Integer year) {
        Long userId = UserContext.getUserId();
        ThrowUtils.throwIf(userId == null, ResponseCode.NOT_LOGIN_ERROR);
        return ResultUtils.success(userService.getUserSignInRecordList(userId, year));
    }

    // endregion

    /**
     * 获取当前登录用户；拦截器已保证非放行路径一定已登录，
     * 这里再兜底一次，避免内部调用或配置变更导致 NPE。
     */
    private User currentUser() {
        User user = UserContext.getUser();
        ThrowUtils.throwIf(user == null, ResponseCode.NOT_LOGIN_ERROR);
        return user;
    }
}
