package cn.csl.api.dto.request.user;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户注册请求体
 *

 */
@Data
@Schema(description = "用户注册请求")
public class UserRegisterRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 3191241716373120793L;

    /**
     * 用户账号
     */
    @Schema(description = "用户账号")
    private String account;

    /**
     * 用户密码
     */
    @Schema(description = "用户密码")
    private String password;

    /**
     * 确认密码
     */
    @Schema(description = "确认密码")
    private String checkPassword;

    /**
     * 验证码
     */
    @Schema(description = "验证码")
    private String captcha;
}
