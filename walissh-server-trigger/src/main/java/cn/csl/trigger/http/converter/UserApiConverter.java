package cn.csl.trigger.http.converter;

import cn.csl.api.dto.request.user.UserAddRequest;
import cn.csl.api.dto.request.user.UserLoginRequest;
import cn.csl.api.dto.request.user.UserQueryRequest;
import cn.csl.api.dto.request.user.UserRegisterRequest;
import cn.csl.api.dto.request.user.UserResetPasswordRequest;
import cn.csl.api.dto.request.user.UserUpdateMyRequest;
import cn.csl.api.dto.request.user.UserUpdateRequest;
import cn.csl.api.dto.response.user.LoginUserVO;
import cn.csl.api.dto.response.user.UserStatsVO;
import cn.csl.api.dto.response.user.UserVO;
import cn.csl.domain.user.model.entity.User;
import cn.csl.domain.user.model.valobj.UserAddCmd;
import cn.csl.domain.user.model.valobj.UserLoginCmd;
import cn.csl.domain.user.model.valobj.UserQuery;
import cn.csl.domain.user.model.valobj.UserRegisterCmd;
import cn.csl.domain.user.model.valobj.UserResetPasswordCmd;
import cn.csl.domain.user.model.valobj.UserStats;
import cn.csl.domain.user.model.valobj.UserUpdateCmd;
import cn.csl.domain.user.model.valobj.UserUpdateMyCmd;
import cn.csl.types.common.PageResult;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

/**
 * 用户 API 对象 ↔ 领域对象转换器。
 * <p>只存在于 trigger 层：入参 Request → 领域命令，领域实体 → 出参 VO。</p>
 */
@Mapper(componentModel = "spring")
public interface UserApiConverter {

    // ==================== Request → 领域命令 ====================

    UserRegisterCmd toRegisterCmd(UserRegisterRequest request);

    UserLoginCmd toLoginCmd(UserLoginRequest request);

    UserAddCmd toAddCmd(UserAddRequest request);

    UserUpdateCmd toUpdateCmd(UserUpdateRequest request);

    UserUpdateMyCmd toUpdateMyCmd(UserUpdateMyRequest request);

    UserResetPasswordCmd toResetPasswordCmd(UserResetPasswordRequest request);

    @Mapping(target = "current", source = "current")
    @Mapping(target = "pageSize", source = "pageSize")
    @Mapping(target = "sortField", source = "sortField")
    @Mapping(target = "sortOrder", source = "sortOrder")
    UserQuery toQuery(UserQueryRequest request);

    // ==================== 领域实体 → 出参 VO ====================

    @Mapping(target = "tagList", source = "tags")
    UserVO toUserVO(User user);

    @Mapping(target = "tagList", source = "tags")
    LoginUserVO toLoginUserVO(User user);

    UserStatsVO toUserStatsVO(UserStats stats);

    List<UserVO> toUserVOList(List<User> users);

    /**
     * 领域分页结果 → API 分页结果。
     */
    default PageResult<UserVO> toUserPage(PageResult<User> page) {
        if (page == null) {
            return null;
        }
        List<UserVO> records = page.getRecords() == null
                ? List.of()
                : page.getRecords()
                  .stream()
                  .map(this::toUserVO)
                  .toList();
        return PageResult.<UserVO>builder()
                .records(records)
                .total(page.getTotal())
                .size(page.getSize())
                .current(page.getCurrent())
                .pages(page.getPages())
                .build();
    }
}
