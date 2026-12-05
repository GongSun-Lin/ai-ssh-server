package cn.csl.infrastructure.adapter.port.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.adk.JsonBaseModel;
import com.google.adk.events.Event;
import com.google.adk.sessions.SessionException;
import com.google.adk.sessions.State;

import java.util.Map;

/**
 * ADK Event 与数据库 JSON 文本之间的编解码。
 *
 * <p>使用 ADK 自己的 Jackson 2 mapper：{@code Event.toJson()} / {@code Event.fromJson()}
 * 底层就是它。{@code SessionJsonConverter} 是 Vertex AI wire format 的 package-private
 * 编解码器，不能用于持久化。</p>
 *
 * <p>关键处理：{@link State#REMOVED} 会被序列化成字符串
 * {@code "__ADK_SENTINEL_REMOVED__"}，但 ADK 没有对应的反序列化器。写入前必须把
 * {@code actions.stateDelta} 中身份为 REMOVED 的值改成 JSON null；读回时
 * {@code EventActions.Builder.stateDelta(Map)} 会把 null 还原成 REMOVED。</p>
 */
final class AdkEventJsonCodec {

    private static final ObjectMapper MAPPER = JsonBaseModel.getMapper();

    private AdkEventJsonCodec() {
    }

    static String toStorageJson(Event event) {
        try {
            ObjectNode tree = MAPPER.valueToTree(event);
            normalizeRemovedSentinel(tree, event);
            return MAPPER.writeValueAsString(tree);
        } catch (RuntimeException | JsonProcessingException e) {
            throw new SessionException(
                    "Failed to serialize ADK event, eventId=" + (event == null ? null : event.id()), e);
        }
    }

    static Event fromStorageJson(String json) {
        try {
            return Event.fromJson(json);
        } catch (RuntimeException e) {
            throw new SessionException("Failed to deserialize ADK event JSON", e);
        }
    }

    /**
     * 语义比较两段 Event JSON。Jackson 的 ObjectNode.equals 不关心对象键顺序，
     * 适合做 appendEvent 的幂等内容比较。
     */
    static boolean sameContent(String left, String right) {
        try {
            return MAPPER.readTree(left).equals(MAPPER.readTree(right));
        } catch (JsonProcessingException e) {
            return false;
        }
    }

    /**
     * 只把真正等于 {@link State#REMOVED} 的对象身份改成 null。
     * 按对象身份判断，避免误伤一个恰好等于 sentinel 字符串的合法业务值。
     */
    private static void normalizeRemovedSentinel(ObjectNode tree, Event event) {
        if (event == null || event.actions() == null) {
            return;
        }
        Map<String, Object> stateDelta = event.actions().stateDelta();
        if (stateDelta == null || stateDelta.isEmpty()) {
            return;
        }
        JsonNode actionsNode = tree.get("actions");
        if (!(actionsNode instanceof ObjectNode actionsObject)) {
            return;
        }
        JsonNode deltaNode = actionsObject.get("stateDelta");
        if (!(deltaNode instanceof ObjectNode deltaObject)) {
            return;
        }
        stateDelta.forEach((key, value) -> {
            if (value == State.REMOVED) {
                deltaObject.putNull(key);
            }
        });
    }
}
