package cn.csl.api.dto.request.user;

import cn.csl.types.enums.user.UserGenderEnum;
import cn.csl.types.enums.user.UserRoleEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 用户更新请求 (管理员）
 */
@Data
@Schema(description = "用户更新请求")
public class UserUpdateRequest implements Serializable {
    /**
     * id
     */
    @Schema(description = "用户 id")
    private Long id;

    /**
     * 用户昵称
     */
    @Schema(description = "用户昵称")
    private String userName;

    /**
     * 用户头像
     */
    @Schema(description = "用户头像")
    private String avatar;

    /**
     * 简介
     */
    @Schema(description = "用户简介")
    private String profile;

    /**
     * 用户角色：super_admin/admin/user/vip
     */
    @Schema(description = "用户角色")
    private UserRoleEnum role;

    /**
     * 性别 0 女 1 男
     */
    @Schema(description = "性别")
    private UserGenderEnum gender;

    /**
     * 用户手机号
     */
    @Schema(description = "用户手机号")
    private String phone;

    /**
     * 用户邮箱
     */
    @Schema(description = "用户邮箱")
    private String email;

    /**
     * 标签列表
     */
    @Schema(description = "用户标签列表")
    private List<String> tagList;

    @Serial
    private static final long serialVersionUID = 1L;
}
