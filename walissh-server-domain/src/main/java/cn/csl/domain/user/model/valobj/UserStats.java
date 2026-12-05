package cn.csl.domain.user.model.valobj;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 用户统计读模型。
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserStats {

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

    /**
     * 创建空的用户统计对象
     */
    public static UserStats empty() {
        return new UserStats(0, 0, 0);
    }
}
