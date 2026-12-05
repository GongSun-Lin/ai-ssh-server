package cn.csl.infrastructure.adapter.repository.convertor;

import cn.csl.domain.user.model.entity.User;
import cn.csl.infrastructure.dao.po.UserPO;
import cn.csl.types.utils.GsonUtils;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.util.List;

/**
 * 用户对象转换器：PO（持久化对象） ↔ 领域实体。
 */
@Mapper(componentModel = "spring")
public interface UserConverter {

    /**
     * 数据对象转领域对象
     */
    @Mapping(target = "tags", source = "tags", qualifiedByName = "jsonToTagList")
    User toDomain(UserPO userPO);

    /**
     * 领域对象转数据对象
     */
    @Mapping(target = "isDelete", ignore = true)
    @Mapping(target = "tags", source = "tags", qualifiedByName = "tagListToJson")
    UserPO toPO(User user);

    /**
     * JSON 字符串 → 标签列表
     */
    @Named("jsonToTagList")
    default List<String> jsonToTagList(String tags) {
        if (StringUtils.isBlank(tags)) {
            return null;
        }
        return GsonUtils.toList(tags, String.class);
    }

    /**
     * 标签列表 → JSON 字符串
     */
    @Named("tagListToJson")
    default String tagListToJson(List<String> tagList) {
        if (CollectionUtils.isEmpty(tagList)) {
            return null;
        }
        return GsonUtils.toJson(tagList);
    }
}
