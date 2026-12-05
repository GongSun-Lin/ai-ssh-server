package cn.csl.domain.user.model.valobj;

import cn.csl.types.enums.user.UserGenderEnum;
import cn.csl.types.enums.user.UserRoleEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 管理员修改用户信息命令。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserUpdateCmd {

    /**
     * id
     */
    private Long id;
    /**
     * 用户昵称
     */
    private String userName;
    /**
     * 性别
     */
    private UserGenderEnum gender;
    /**
     * 用户简介
     */
    private String profile;
    /**
     * 用户手机号
     */
    private String phone;
    /**
     * 用户邮箱
     */
    private String email;
    /**
     * 用户角色
     */
    private UserRoleEnum role;
    /**
     * 用户头像
     */
    private String avatar;
    /**
     * 标签列表
     */
    private List<String> tagList;
}
