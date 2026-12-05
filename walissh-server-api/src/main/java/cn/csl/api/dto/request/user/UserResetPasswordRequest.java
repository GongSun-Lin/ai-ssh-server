package cn.csl.api.dto.request.user;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户重置密码请求
 */
@Data
@Schema(description = "用户重置密码请求")
public class UserResetPasswordRequest implements Serializable {

    /**
     * 旧密码
     */
    @Schema(description = "旧密码")
    private String oldPassword;

    /**
     * 校验密码
     */
    @Schema(description = "校验密码")
    private String checkPassword;

    /**
     * 新密码
     */
    @Schema(description = "新密码")
    private String newPassword;

    @Serial
    private static final long serialVersionUID = 1L;
}
