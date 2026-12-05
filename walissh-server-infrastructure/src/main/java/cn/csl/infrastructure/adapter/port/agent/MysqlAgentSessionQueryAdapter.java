package cn.csl.infrastructure.adapter.port.agent;

import cn.csl.domain.agent.adapter.port.AgentSessionQueryPort;
import cn.csl.domain.agent.model.valobj.AgentSessionDetailVO;
import cn.csl.domain.agent.model.valobj.AgentSessionMessageVO;
import cn.csl.domain.agent.model.valobj.AgentSessionPageVO;
import cn.csl.domain.agent.model.valobj.AgentSessionSummaryVO;
import cn.csl.domain.agent.model.valobj.AgentStreamEvent;
import cn.csl.domain.agent.model.valobj.enums.AgentEventType;
import cn.csl.domain.agent.service.chat.converter.AgentStreamEventConverter;
import cn.csl.infrastructure.dao.AdkEventMapper;
import cn.csl.infrastructure.dao.AdkSessionMapper;
import cn.csl.infrastructure.dao.po.AdkEventPO;
import cn.csl.infrastructure.dao.po.AdkSessionPO;
import cn.csl.infrastructure.dao.po.AdkSessionSummaryPO;
import com.google.adk.events.Event;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * 会话列表/详情/标题/删除的 MySQL 适配器。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MysqlAgentSessionQueryAdapter implements AgentSessionQueryPort {

    private static final int TITLE_SOURCE_USER = 3;
    private static final int MAX_PAGE_SIZE = 100;

    private final AdkSessionMapper sessionMapper;
    private final AdkEventMapper eventMapper;

    @Override
    @Transactional(readOnly = true)
    public AgentSessionPageVO pageSessions(String appName, String userId,
                                           String keyword, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
        String safeKeyword = StringUtils.trimToNull(keyword);

        long total = sessionMapper.countByUser(appName, userId, safeKeyword);
        List<AgentSessionSummaryVO> records = List.of();
        if (total > 0) {
            int offset = (safePage - 1) * safePageSize;
            records = sessionMapper.selectSummaryPage(
                            appName, userId, safeKeyword, offset, safePageSize)
                    .stream()
                    .map(this::toSummary)
                    .toList();
        }
        return AgentSessionPageVO.builder()
                .total(total)
                .page(safePage)
                .pageSize(safePageSize)
                .records(records)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AgentSessionDetailVO getSessionDetail(String appName, String userId, String sessionId) {
        AdkSessionPO sessionPO = sessionMapper.selectByBusinessKey(appName, userId, sessionId);
        if (sessionPO == null) {
            return null;
        }

        List<AdkEventPO> rows = eventMapper.selectAllAsc(appName, userId, sessionId);
        List<AgentSessionMessageVO> messages = toMessages(rows);
        String title = StringUtils.defaultIfBlank(sessionPO.getTitle(), firstUserText(messages));

        return AgentSessionDetailVO.builder()
                .sessionId(sessionPO.getSessionId())
                .title(StringUtils.defaultIfBlank(title, "新会话"))
                .createTime(sessionPO.getCreateTime())
                .lastUpdateTime(toLocalDateTime(sessionPO.getLastUpdateTimeMs()))
                .eventCount(rows.size())
                .messages(messages)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTitle(String appName, String userId, String sessionId, String title) {
        String normalized = StringUtils.trimToNull(title);
        if (normalized == null) {
            return false;
        }
        return sessionMapper.updateTitle(
                appName, userId, sessionId, normalized, TITLE_SOURCE_USER) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteSession(String appName, String userId, String sessionId) {
        AdkSessionPO sessionPO = sessionMapper.selectByBusinessKeyForUpdate(appName, userId, sessionId);
        if (sessionPO == null) {
            return false;
        }
        eventMapper.deleteBySession(appName, userId, sessionId);
        sessionMapper.deleteByPrimaryKey(sessionPO.getId());
        return true;
    }

    private AgentSessionSummaryVO toSummary(AdkSessionSummaryPO po) {
        String firstUserMessage = po.getFirstUserMessage();
        String title = StringUtils.defaultIfBlank(po.getTitle(), firstUserMessage);
        return AgentSessionSummaryVO.builder()
                .sessionId(po.getSessionId())
                .title(StringUtils.defaultIfBlank(title, "新会话"))
                .createTime(po.getCreateTime())
                .lastUpdateTime(toLocalDateTime(po.getLastUpdateTimeMs()))
                .eventCount(po.getEventCount() == null ? 0L : po.getEventCount())
                .firstUserMessage(firstUserMessage)
                .lastMessage(po.getLastMessage())
                .build();
    }

    private List<AgentSessionMessageVO> toMessages(List<AdkEventPO> rows) {
        List<AgentSessionMessageVO> messages = new ArrayList<>();
        for (AdkEventPO row : rows) {
            Event event;
            try {
                event = AdkEventJsonCodec.fromStorageJson(row.getEventJson());
            } catch (RuntimeException e) {
                log.warn("跳过无法解析的 ADK 事件, eventId={}", row.getEventId(), e);
                continue;
            }

            for (AgentStreamEvent streamEvent : AgentStreamEventConverter.convert(event)) {
                if (streamEvent.getType() == AgentEventType.DONE
                        || streamEvent.getType() == AgentEventType.EMPTY) {
                    continue;
                }
                messages.add(AgentSessionMessageVO.builder()
                        .eventSeq(row.getEventSeq() == null ? 0L : row.getEventSeq())
                        .author(streamEvent.getAuthor())
                        .type(streamEvent.getType().getCode())
                        .text(streamEvent.getType() == AgentEventType.ERROR
                                ? streamEvent.getErrorMessage() : streamEvent.getText())
                        .toolName(streamEvent.getToolName())
                        .toolCallId(streamEvent.getToolCallId())
                        .toolArgs(streamEvent.getToolArgs())
                        .mimeType(streamEvent.getMimeType())
                        .fileUri(streamEvent.getFileUri())
                        .timestamp(streamEvent.getTimestamp())
                        .partial(streamEvent.isPartial())
                        .turnComplete(streamEvent.isTurnComplete())
                        .build());
            }
        }
        return messages;
    }

    private static String firstUserText(List<AgentSessionMessageVO> messages) {
        return messages.stream()
                .filter(message -> "user".equalsIgnoreCase(message.getAuthor()))
                .filter(message -> AgentEventType.TEXT.getCode().equals(message.getType()))
                .map(AgentSessionMessageVO::getText)
                .filter(StringUtils::isNotBlank)
                .findFirst()
                .orElse(null);
    }

    private static LocalDateTime toLocalDateTime(Long epochMillis) {
        return epochMillis == null
                ? null
                : LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault());
    }
}
