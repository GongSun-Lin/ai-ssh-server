package cn.csl.api.dto.request.user;

import cn.csl.types.common.PageRequest;
import cn.csl.types.enums.user.UserGenderEnum;
import cn.csl.types.enums.user.UserRoleEnum;
import cn.csl.types.enums.user.UserStatusEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 用户查询请求
 *

 */
@EqualsAndHashCode(callSuper = true)
@Data
@Schema(description = "用户查询请求")
public class UserQueryRequest extends PageRequest implements Serializable {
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
     * 性别 0 女 1 男
     */
    @Schema(description = "性别")
    private UserGenderEnum gender;

    /**
     * 用户简介
     */
    @Schema(description = "用户简介")
    private String profile;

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
     * 用户角色：super_admin/admin/user/vip
     */
    @Schema(description = "用户角色")
    private UserRoleEnum role;

    /**
     * 用户状态：normal/banned
     */
    @Schema(description = "用户状态")
    private UserStatusEnum status;

    /**
     * 标签列表
     */
    @Schema(description = "用户标签列表")
    private List<String> tagList;

    @Serial
    private static final long serialVersionUID = 1L;
}
