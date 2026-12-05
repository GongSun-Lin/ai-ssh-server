package cn.csl.infrastructure.dao.po;

import lombok.Data;

/**
 * 用户统计查询结果（持久化对象）。
 */
@Data
public class UserStatsPO {

    /**
     * 用户总数
     */
    private long total;

    /**
     * 正常状态用户数
     */
    private long active;

    /**
     * 已封禁用户数
     */
    private long frozen;
}
