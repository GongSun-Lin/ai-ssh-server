package cn.csl.api.dto.request.user;

import cn.csl.types.enums.user.UserRoleEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 用户创建请求
 *
 */
@Data
@Schema(description = "用户创建请求")
public class UserAddRequest implements Serializable {

    /**
     * 用户昵称
     */
    @Schema(description = "用户昵称")
    private String userName;

    /**
     * 账号
     */
    @Schema(description = "用户账号")
    private String account;

    /**
     * 用户头像
     */
    @Schema(description = "用户头像")
    private String avatar;

    /**
     * 用户角色
     */
    @Schema(description = "用户角色")
    private UserRoleEnum role;

    /**
     * 标签列表
     */
    @Schema(description = "用户标签列表")
    private List<String> tagList;

    @Serial
    private static final long serialVersionUID = 1L;
}
