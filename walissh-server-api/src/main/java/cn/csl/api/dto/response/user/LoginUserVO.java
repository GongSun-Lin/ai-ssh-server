package cn.csl.api.dto.response.user;


import cn.csl.types.enums.user.UserGenderEnum;
import cn.csl.types.enums.user.UserRoleEnum;
import cn.csl.types.enums.user.UserStatusEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 已登录用户视图（脱敏）
 *
 **/
@Data
@Accessors(chain = true)
@Schema(description = "已登录用户视图（脱敏）")
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LoginUserVO implements Serializable {

    /**
     * 用户 id
     */
    @Schema(description = "用户 id")
    private Long id;

    /**
     * 账号
     */
    @Schema(description = "用户")
    private String account;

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
     * 标签列表
     */
    @Schema(description = "用户标签")
    private List<String> tagList;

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
     * 创建时间
     */
    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    /**
     * 编辑时间
     */
    @Schema(description = "编辑时间")
    private LocalDateTime editTime;

    /**
     * 更新时间
     */
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Serial
    private static final long serialVersionUID = 1L;
}