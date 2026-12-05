package cn.csl.domain.agent.model.valobj.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * @Author 陈世流
 * @Date 2026/11/28 15:15
 * @Description: mcp请求鉴权放置位置
 */
@Getter
@RequiredArgsConstructor
public enum McpApiKeyLocation {
    HEADER("header"),
    QUERY("query");

    private final String location;

    public static McpApiKeyLocation of(String location) {
        for (McpApiKeyLocation value : McpApiKeyLocation.values()) {
            if (value.location.equals(location)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Invalid McpApiKeyLocation: " + location);
    }
}
