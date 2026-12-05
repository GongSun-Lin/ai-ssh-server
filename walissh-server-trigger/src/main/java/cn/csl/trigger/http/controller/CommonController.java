package cn.csl.trigger.http.controller;


import cn.csl.api.dto.response.common.EnumVO;
import cn.csl.trigger.http.component.EnumCatalog;
import cn.csl.api.response.BaseResponse;
import cn.csl.api.response.ResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 公共接口
 *
 */
@Slf4j
@RestController
@RequestMapping("/common")
@RequiredArgsConstructor
@Tag(name = "CommonController", description = "公共相关操作")
public class CommonController {

    private final EnumCatalog enumCatalog;

    /**
     * 获取包下所有枚举（enumName / enumValueList），供前端动态渲染下拉框、标签映射等
     *
     * @return 枚举列表
     */
    @GetMapping("/get/enums")
    @Operation(summary = "获取枚举列表", description = "获取包下所有枚举（enumName / enumValueList），供前端动态渲染下拉框、标签映射等")
    public BaseResponse<List<EnumVO>> getAllEnums() {
        return ResultUtils.success(enumCatalog.getEnumCache());
    }


}
