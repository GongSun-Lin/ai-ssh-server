package cn.csl.infrastructure.adapter.repository;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import cn.csl.domain.user.adapter.repository.UserRepository;
import cn.csl.domain.user.model.entity.User;
import cn.csl.domain.user.model.valobj.UserQuery;
import cn.csl.domain.user.model.valobj.UserStats;
import cn.csl.infrastructure.adapter.repository.convertor.UserConverter;
import cn.csl.infrastructure.dao.UserMapper;
import cn.csl.infrastructure.dao.po.UserPO;
import cn.csl.infrastructure.dao.po.UserStatsPO;
import cn.csl.types.common.PageResult;
import cn.csl.types.constant.CommonConstant;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.enums.user.UserStatusEnum;
import cn.csl.types.exception.BusinessException;
import cn.csl.types.utils.SqlUtils;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 用户仓储实现。
 * <p>负责 PO ↔ 领域对象转换、分页条件组装，以及把数据库异常翻译成领域可理解的异常。</p>
 */
@Repository
@RequiredArgsConstructor
public class UserRepositoryImpl implements UserRepository {

    private final UserMapper userMapper;
    private final UserConverter userConverter;

    /**
     * 根据 id 查询用户。
     * @param id
     * @return
     */
    @Override
    public User findById(Long id) {
        return userConverter.toDomain(userMapper.selectById(id));
    }

    /**
     * 根据账号查询用户。
     * @param account
     * @return
     */
    @Override
    public User findByAccount(String account) {
        return userConverter.toDomain(userMapper.selectByAccount(account));
    }

    /**
     * 校验账号是否已存在。
     * @param account
     * @return
     */
    @Override
    public boolean existsByAccount(String account) {
        return userMapper.existsByAccount(account);
    }

    /**
     * 保存用户。
     * @param user
     * @return
     */
    @Override
    public Long save(User user) {
        UserPO userPO = userConverter.toPO(user);
        try {
            int result = userMapper.insert(userPO);
            return result > 0 ? userPO.getId() : null;
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "账号已存在！");
        }
    }

    /**
     * 更新用户。
     * <p>MyBatis-Plus 默认忽略 null 字段；手机号 / 邮箱显式传空串时，通过 UpdateWrapper 写入 NULL，
     * 避免唯一索引因多个空串而冲突。</p>
     */
    @Override
    public boolean update(User user) {
        if (user == null || user.getId() == null) {
            return false;
        }
        UserPO userPO = userConverter.toPO(user);
        // 手机号 / 邮箱需要特殊处理，先取出原始值并从实体中移除，避免和 UpdateWrapper 重复 SET
        String rawPhone = userPO.getPhone();
        String rawEmail = userPO.getEmail();
        userPO.setPhone(null);
        userPO.setEmail(null);

        try {
            if (rawPhone == null && rawEmail == null) {
                if (!hasUpdatableField(userPO)) {
                    return true;
                }
                return userMapper.updateById(userPO) > 0;
            }
            LambdaUpdateWrapper<UserPO> updateWrapper =
                    userMapper.getLambdaUpdateWrapper(user.getId(), rawPhone, rawEmail);
            return userMapper.update(userPO, updateWrapper) > 0;
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ResponseCode.DUPLICATE_KEY_ERROR, "手机号或邮箱已存在！");
        }
    }

    /**
     * 更新用户登录信息
     */
    @Override
    public boolean updateLoginInfo(User user) {
        if (user == null || user.getId() == null) {
            return false;
        }
        UserPO userPO = UserPO.builder()
                .id(user.getId())
                .lastLoginIp(user.getLastLoginIp())
                .lastLoginTime(user.getLastLoginTime())
                .build();
        return userMapper.updateById(userPO) > 0;
    }

    /**
     * 根据 id 删除用户。
     * @param id
     * @return
     */
    @Override
    public boolean removeById(Long id) {
        return userMapper.deleteById(id) > 0;
    }

    /**
     * 分页查询用户。
     * @param query
     * @return
     */
    @Override
    public PageResult<User> page(UserQuery query) {
        if (query == null) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "请求参数为空");
        }
        Page<UserPO> page = new Page<>(query.getCurrent(), query.getPageSize());
        Page<UserPO> result = userMapper.selectPage(page, buildQueryWrapper(query));

        List<User> records = result.getRecords().stream()
                .map(userConverter::toDomain)
                .toList();

        return PageResult.<User>builder()
                .records(records)
                .total(result.getTotal())
                .size(result.getSize())
                .current(result.getCurrent())
                .pages(result.getPages())
                .build();
    }

    /**
     * 查询用户统计信息。
     * @return
     */
    @Override
    public UserStats stats() {
        UserStatsPO statsPO = userMapper.selectUserStats(
                UserStatusEnum.NORMAL.getValue(),
                UserStatusEnum.BANNED.getValue()
        );
        if (statsPO == null) {
            return UserStats.empty();
        }
        return UserStats.builder()
                .total(statsPO.getTotal())
                .active(statsPO.getActive())
                .frozen(statsPO.getFrozen())
                .build();
    }

    /**
     * 根据 id 查询用户头像。
     * @param id
     * @return
     */
    @Override
    public String findAvatarById(Long id) {
        return userMapper.selectAvatarById(id);
    }

    /**
     * 组装分页查询条件。
     * <p>逻辑删除条件由 MyBatis-Plus 全局配置自动追加。</p>
     */
    private QueryWrapper<UserPO> buildQueryWrapper(UserQuery query) {
        QueryWrapper<UserPO> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(query.getId() != null, "id", query.getId());
        queryWrapper.eq(query.getRole() != null, "role", query.getRole());
        queryWrapper.eq(query.getStatus() != null, "status", query.getStatus());
        queryWrapper.eq(query.getGender() != null, "gender", query.getGender());
        queryWrapper.like(StringUtils.isNotBlank(query.getPhone()), "phone", query.getPhone());
        queryWrapper.like(StringUtils.isNotBlank(query.getEmail()), "email", query.getEmail());
        queryWrapper.like(StringUtils.isNotBlank(query.getProfile()), "profile", query.getProfile());
        queryWrapper.like(StringUtils.isNotBlank(query.getUserName()), "user_name", query.getUserName());
        if (CollectionUtils.isNotEmpty(query.getTagList())) {
            for (String tag : query.getTagList()) {
                queryWrapper.like("tags", "\"" + tag + "\"");
            }
        }
        queryWrapper.orderBy(
                SqlUtils.validSortField(query.getSortField()),
                CommonConstant.SORT_ORDER_ASC.equals(query.getSortOrder()),
                query.getSortField()
        );
        return queryWrapper;
    }

    /**
     * 判断除 id 外是否还有需要更新的字段。
     */
    private boolean hasUpdatableField(UserPO userPO) {
        return userPO.getAccount() != null
                || userPO.getPassword() != null
                || userPO.getUserName() != null
                || userPO.getAvatar() != null
                || userPO.getGender() != null
                || userPO.getProfile() != null
                || userPO.getTags() != null
                || userPO.getPhone() != null
                || userPO.getEmail() != null
                || userPO.getRole() != null
                || userPO.getStatus() != null
                || userPO.getCreateTime() != null
                || userPO.getEditTime() != null
                || userPO.getUpdateTime() != null
                || userPO.getLastLoginTime() != null
                || userPO.getLastLoginIp() != null;
    }
}
