package cn.csl.domain.agent.model.valobj;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会话详情。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentSessionDetailVO {
    private String sessionId;
    private String title;
    private LocalDateTime createTime;
    private LocalDateTime lastUpdateTime;
    private long eventCount;
    private List<AgentSessionMessageVO> messages;
}
