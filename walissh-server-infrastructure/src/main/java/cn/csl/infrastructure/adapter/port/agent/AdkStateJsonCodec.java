package cn.csl.infrastructure.adapter.port.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.adk.JsonBaseModel;
import com.google.adk.sessions.SessionException;
import com.google.adk.sessions.State;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ADK state Map 与数据库 JSON 文本之间的编解码。
 *
 * <p>必须使用 ADK 的 {@link JsonBaseModel#getMapper()}（Jackson 2），
 * 不要使用 Spring Boot 4 默认的 Jackson 3 ObjectMapper，否则类型/命名行为不一致。</p>
 */
final class AdkStateJsonCodec {

    private static final ObjectMapper MAPPER = JsonBaseModel.getMapper();

    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE =
            new TypeReference<>() {
            };

    private AdkStateJsonCodec() {
    }

    static String toJson(Map<String, Object> state) {
        Map<String, Object> safe = new LinkedHashMap<>();
        if (state != null) {
            state.forEach((key, value) -> {
                // null 与 State.REMOVED 都不应落库；REMOVED 代表删除。
                if (key != null && value != null && value != State.REMOVED) {
                    safe.put(key, value);
                }
            });
        }
        try {
            return MAPPER.writeValueAsString(safe);
        } catch (JsonProcessingException e) {
            throw new SessionException("Failed to serialize ADK state", e);
        }
    }

    static Map<String, Object> fromJson(String json) {
        if (json == null || json.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            return MAPPER.readValue(json, MAP_TYPE);
        } catch (JsonProcessingException e) {
            throw new SessionException("Failed to deserialize ADK state", e);
        }
    }
}
