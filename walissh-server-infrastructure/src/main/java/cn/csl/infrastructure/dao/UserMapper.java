package cn.csl.infrastructure.dao;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import cn.csl.infrastructure.dao.po.UserPO;
import cn.csl.infrastructure.dao.po.UserStatsPO;
import org.apache.commons.lang3.StringUtils;
import org.apache.ibatis.annotations.Param;

/**
 * 用户数据库操作。
 * <p>只负责数据库访问，不接收 API DTO，不包含查询条件组装之外的技术细节。</p>
 */
public interface UserMapper extends BaseMapper<UserPO> {

    /**
     * 根据账号查询用户
     *
     * @param account 账号
     * @return 用户
     */
    default UserPO selectByAccount(String account) {
        return this.selectOne(
                new LambdaQueryWrapper<UserPO>()
                        .eq(UserPO::getAccount, account)
        );
    }

    /**
     * 根据账号查询用户是否存在
     *
     * @param account 账号
     * @return 用户是否存在
     */
    default boolean existsByAccount(String account) {
        return this.exists(
                new LambdaQueryWrapper<UserPO>()
                        .eq(UserPO::getAccount, account)
        );
    }

    /**
     * 统计用户总数、正常用户数、已封禁用户数
     *
     * @param activeStatus 正常状态值（UserStatusEnum.NORMAL）
     * @param frozenStatus 封禁状态值（UserStatusEnum.BANNED）
     * @return 用户统计数据
     */
    UserStatsPO selectUserStats(@Param("activeStatus") Integer activeStatus,
                                @Param("frozenStatus") Integer frozenStatus);

    /**
     * 根据 id 获取用户头像
     *
     * @param id id
     * @return 用户头像
     */
    default String selectAvatarById(Long id) {
        UserPO userPO = this.selectOne(
                new LambdaQueryWrapper<UserPO>()
                        .select(UserPO::getAvatar)
                        .eq(UserPO::getId, id)
        );
        return userPO == null ? null : userPO.getAvatar();
    }

    /**
     * 根据用户 id、手机号、邮箱获取更新条件。
     * <p>手机号 / 邮箱传空串时统一写 NULL：数据库唯一索引允许多个 NULL，但不允许多个空串。</p>
     *
     * @param userId   用户 id
     * @param rawPhone 手机号
     * @param rawEmail 邮箱
     * @return 更新条件
     */
    default LambdaUpdateWrapper<UserPO> getLambdaUpdateWrapper(Long userId, String rawPhone, String rawEmail) {
        LambdaUpdateWrapper<UserPO> updateWrapper = new LambdaUpdateWrapper<UserPO>()
                .eq(UserPO::getId, userId);
        if (rawPhone != null) {
            updateWrapper.set(UserPO::getPhone, StringUtils.trimToNull(rawPhone));
        }
        if (rawEmail != null) {
            updateWrapper.set(UserPO::getEmail, StringUtils.trimToNull(rawEmail));
        }
        return updateWrapper;
    }
}
