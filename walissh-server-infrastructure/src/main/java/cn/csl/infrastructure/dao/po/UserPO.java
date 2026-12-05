package cn.csl.infrastructure.dao.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import cn.csl.types.enums.user.UserGenderEnum;
import cn.csl.types.enums.user.UserRoleEnum;
import cn.csl.types.enums.user.UserStatusEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户
 *
 */
@TableName(value = "user")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserPO implements Serializable {

    /**
     * id
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    /**
     * 用户账号
     */
    private String account;
    /**
     * 用户密码
     */
    private String password;
    /**
     * 用户昵称
     */
    private String userName;
    /**
     * 用户头像
     */
    private String avatar;
    /**
     * 性别 0 女 1 男
     */
    private UserGenderEnum gender;
    /**
     * 用户简介
     */
    private String profile;
    /**
     * 标签列表 json
     */
    private String tags;
    /**
     * 用户手机号
     */
    private String phone;
    /**
     * 用户邮箱
     */
    private String email;
    /**
     * 用户角色：super_admin/admin/user/vip
     */
    private UserRoleEnum role;
    /**
     * 用户状态：normal/banned
     */
    private UserStatusEnum status;
    /**
     * 创建时间
     */
    private LocalDateTime createTime;
    /**
     * 编辑时间  用户自己编辑信息更新的时间
     */
    private LocalDateTime editTime;
    /**
     * 更新时间 当前纪录发生任何变化更改数据库信息的时间
     */
    private LocalDateTime updateTime;
    /**
     * 最后登录时间
     */
    private LocalDateTime lastLoginTime;
    /**
     * 最后登录ip
     */
    private String lastLoginIp;
    /**
     * 是否删除 0 - 未删除，1 - 已删除
     */
    private Integer isDelete;
}
