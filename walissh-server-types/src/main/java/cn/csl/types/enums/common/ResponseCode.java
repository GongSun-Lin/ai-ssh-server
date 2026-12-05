package cn.csl.types.enums.common;

import cn.hutool.core.lang.ansi.Ansi8BitColor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 自定义错误码
 *
 */
@Getter
@RequiredArgsConstructor
public enum ResponseCode {

    SUCCESS(0, "ok"),
    PARAMS_ERROR(40000, "请求参数错误!"),
    CRAWLER_DETECT_ERROR(40001, "爬虫检测错误!"),
    NOT_LOGIN_ERROR(40100, "未登录！"),
    NO_AUTH_ERROR(40101, "无权限！"),
    NOT_FOUND_ERROR(40400, "请求数据不存在！"),
    FORBIDDEN_ERROR(40300, "禁止访问！"),
    DISABLE_ACCOUNT_ERROR(40401, "账号已封禁！"),
    SYSTEM_ERROR(50000, "系统内部异常！"),
    OPERATION_ERROR(50001, "操作失败！"),
    TOO_MANY_REQUESTS(42900, "请求过于频繁！"),
    CRAWLER_WARN(42910, "访问过于频繁！"),
    CRAWLER_BAN(42920, "访问频繁已被封禁！"),
    FALLBACK_ERROR(50002, "服务异常！"),
    DUPLICATE_KEY_ERROR(50003, "重复键异常！"),
    E0001(50004, "智能体ID不存在！"),
    E0002(50005, "智能体MCP配置不在可加载范围！"),
    SESSION_NOT_FOUND(50006, "会话不存在！");
    /**
     * 状态码
     */
    private final int code;

    /**
     * 信息
     */
    private final String message;

}
