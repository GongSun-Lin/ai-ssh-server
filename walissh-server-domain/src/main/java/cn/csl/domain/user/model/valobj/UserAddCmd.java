package cn.csl.domain.user.model.valobj;

import cn.csl.types.enums.user.UserRoleEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 管理员创建用户命令。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserAddCmd {

    /**
     * 用户名
     */
    private String userName;

    /**
     * 账号
     */
    private String account;

    /**
     * 头像
     */
    private String avatar;

    /**
     * 角色
     */
    private UserRoleEnum role;

    /**
     * 标签列表
     */
    private List<String> tagList;
}
