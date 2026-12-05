package cn.csl.infrastructure.dao.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * ADK 事件表
 * @TableName adk_event
 */
@TableName(value ="adk_event")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdkEventPO implements Serializable {
    /**
     * 主键（雪花 ID）
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * ADK appName
     */
    private String appName;

    /**
     * ADK userId
     */
    private String userId;

    /**
     * ADK Session.id
     */
    private String sessionId;

    /**
     * ADK Event.id；同一会话内唯一，幂等键
     */
    private String eventId;

    /**
     * 会话内严格递增序号，由 adk_session.next_event_seq 在行锁内分配
     */
    private Long eventSeq;

    /**
     * Event.invocationId（投影列）
     */
    private String invocationId;

    /**
     * Event.author（投影列）
     */
    private String author;

    /**
     * Event.timestamp，epoch 毫秒（UTC）
     */
    private Long eventTimestampMs;

    /**
     * Event.partial；partial 事件按契约不落库，正常恒 0
     */
    private Integer isPartial;

    /**
     * 落库时间（仅供运维）
     */
    private LocalDateTime createTime;

    /**
     * Event.toJson() 完整 JSON；stateDelta 中的 REMOVED 已归一为 null
     */
    private String eventJson;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}