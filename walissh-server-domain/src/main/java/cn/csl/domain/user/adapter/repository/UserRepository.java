package cn.csl.domain.user.adapter.repository;

import cn.csl.domain.user.model.entity.User;
import cn.csl.domain.user.model.valobj.UserQuery;
import cn.csl.domain.user.model.valobj.UserStats;
import cn.csl.types.common.PageResult;

/**
 * 用户仓储接口
 */
public interface UserRepository {
    /**
     * 根据id查询用户
     */
    User findById(Long id);

    /**
     * 根据账号查询用户
     */
    User findByAccount(String account);

    /**
     * 根据账号查询用户是否存在
     */
    boolean existsByAccount(String account);

    /**
     * 保存用户
     */
    Long save(User user);

    /**
     * 更新用户
     */
    boolean update(User user);

    /**
     * 更新用户登录信息
     */
    boolean updateLoginInfo(User user);

    /**
     * 根据id删除用户
     */
    boolean removeById(Long id);

    /**
     * 分页查询用户
     */
    PageResult<User> page(UserQuery query);

    /**
     * 统计用户数量
     */
    UserStats stats();

    /**
     * 根据id查询用户头像
     */
    String findAvatarById(Long id);
}
