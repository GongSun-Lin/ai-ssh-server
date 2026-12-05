package cn.csl.domain.user.adapter.port;

import java.util.List;

/**
 * 用户签到端口。
 */
public interface SignInPort {

    /**
     * 用户当日签到
     *
     * @param userId 用户 id
     * @return 是否签到成功
     */
    boolean signIn(long userId);

    /**
     * 查询某年的签到记录（一年中的第几天）
     *
     * @param userId 用户 id
     * @param year   年份，为空时取当前年份
     * @return 签到日期列表
     */
    List<Integer> records(long userId, Integer year);
}
