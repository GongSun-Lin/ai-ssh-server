package cn.csl.domain.user.model.valobj;

import cn.csl.types.constant.CommonConstant;
import cn.csl.types.enums.user.UserGenderEnum;
import cn.csl.types.enums.user.UserRoleEnum;
import cn.csl.types.enums.user.UserStatusEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 用户分页查询条件。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserQuery {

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
     * 用户状态
     */
    private UserStatusEnum status;
    /**
     * 标签列表
     */
    private List<String> tagList;
    /**
     * 当前页码
     */
    @Builder.Default
    private int current = 1;
    /**
     * 每页大小
     */
    @Builder.Default
    private int pageSize = 10;
    /**
     * 排序字段
     */
    private String sortField;
    /**
     * 排序顺序
     */
    @Builder.Default
    private String sortOrder = CommonConstant.SORT_ORDER_ASC;
}
