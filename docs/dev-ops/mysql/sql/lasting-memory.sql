use `walissh`;

-- ============================================================
-- 1. 会话表：ADK Session 聚合根
-- ============================================================
create table if not exists `adk_session`
(
    `id`                  bigint unsigned                                             not null comment '主键（雪花 ID）',
    `app_name`            varchar(128) character set utf8mb4 collate utf8mb4_0900_bin not null comment 'ADK appName',
    `user_id`             varchar(128) character set utf8mb4 collate utf8mb4_0900_bin not null comment 'ADK userId',
    `session_id`          varchar(128) character set utf8mb4 collate utf8mb4_0900_bin not null comment 'ADK Session.id，UUID 或客户端指定',
    `title`               varchar(255)                                                         null comment '会话标题；空表示未生成',
    `title_source`        tinyint unsigned                                            not null default 0 comment '0-未生成 1-首条用户消息 2-LLM生成 3-用户修改',
    `state`               longtext                                                    not null comment '会话级 state JSON（只含无前缀键；app:/user: 拆到全局状态表，temp: 丢弃）',
    `last_update_time_ms` bigint unsigned                                             not null default 0 comment 'ADK Session.lastUpdateTime，epoch 毫秒（UTC），单调不减',
    `next_event_seq`      bigint unsigned                                             not null default 0 comment '会话内事件序号计数器，append 时在行锁内自增',
    `version`             bigint unsigned                                             not null default 0 comment '写版本号，每次写 +1（诊断/未来 CAS 用）',
    `create_time`         datetime(3)                                                 not null default CURRENT_TIMESTAMP(3) comment '创建时间（仅供运维）',
    `update_time`         datetime(3)                                                 not null default CURRENT_TIMESTAMP(3) on update CURRENT_TIMESTAMP(3) comment '更新时间（仅供运维）',
    primary key (`id`),
    unique key `uk_adk_session_business` (`app_name`, `user_id`, `session_id`),
    key `idx_adk_session_list` (`app_name`, `user_id`, `last_update_time_ms`, `session_id`),
    key `idx_adk_session_title` (`app_name`, `user_id`, `title`),
    key `idx_adk_session_ttl` (`last_update_time_ms`)
) engine = InnoDB
  default charset = utf8mb4
  collate = utf8mb4_0900_ai_ci
  row_format = DYNAMIC comment = 'ADK 会话表';

-- ============================================================
-- 2. 事件表：一行一个 Event，随会话级联删除
-- ============================================================
create table if not exists `adk_event`
(
    `id`                 bigint unsigned                                             not null comment '主键（雪花 ID）',
    `app_name`           varchar(128) character set utf8mb4 collate utf8mb4_0900_bin not null comment 'ADK appName',
    `user_id`            varchar(128) character set utf8mb4 collate utf8mb4_0900_bin not null comment 'ADK userId',
    `session_id`         varchar(128) character set utf8mb4 collate utf8mb4_0900_bin not null comment 'ADK Session.id',
    `event_id`           varchar(128) character set utf8mb4 collate utf8mb4_0900_bin not null comment 'ADK Event.id；同一会话内唯一，幂等键',
    `event_seq`          bigint unsigned                                             not null comment '会话内严格递增序号，由 adk_session.next_event_seq 在行锁内分配',
    `invocation_id`      varchar(256) character set utf8mb4 collate utf8mb4_0900_bin null comment 'Event.invocationId（投影列）',
    `author`             varchar(128) character set utf8mb4 collate utf8mb4_0900_bin null comment 'Event.author（投影列）',
    `event_timestamp_ms` bigint unsigned                                             not null comment 'Event.timestamp，epoch 毫秒（UTC）',
    `is_partial`         tinyint unsigned                                            not null default 0 comment 'Event.partial；partial 事件按契约不落库，正常恒 0',
    `event_json`         longtext                                                    not null comment 'Event.toJson() 完整 JSON；stateDelta 中的 REMOVED 已归一为 null',
    `create_time`        datetime(3)                                                 not null default CURRENT_TIMESTAMP(3) comment '落库时间（仅供运维）',
    primary key (`id`),
    unique key `uk_adk_event_event` (`app_name`, `user_id`, `session_id`, `event_id`),
    unique key `uk_adk_event_seq` (`app_name`, `user_id`, `session_id`, `event_seq`),
    key `idx_adk_event_query` (`app_name`, `user_id`, `session_id`, `event_timestamp_ms`, `event_seq`),
    constraint `fk_adk_event_session` foreign key (`app_name`, `user_id`, `session_id`)
        references `adk_session` (`app_name`, `user_id`, `session_id`) on delete cascade
) engine = InnoDB
  default charset = utf8mb4
  collate = utf8mb4_0900_ai_ci
  row_format = DYNAMIC comment = 'ADK 事件表';

-- ============================================================
-- 3. app 级全局状态：一个 app 一行，键已去掉 app: 前缀
-- ============================================================
create table if not exists `adk_app_state`
(
    `app_name`    varchar(128) character set utf8mb4 collate utf8mb4_0900_bin not null comment 'ADK appName',
    `state`       longtext                                                    not null comment 'app: 前缀键去掉前缀后的 JSON',
    `version`     bigint unsigned                                             not null default 0 comment '写版本号',
    `create_time` datetime(3)                                                 not null default CURRENT_TIMESTAMP(3) comment '创建时间',
    `update_time` datetime(3)                                                 not null default CURRENT_TIMESTAMP(3) on update CURRENT_TIMESTAMP(3) comment '更新时间',
    primary key (`app_name`)
) engine = InnoDB
  default charset = utf8mb4
  collate = utf8mb4_0900_ai_ci comment = 'ADK 应用级全局状态';

-- ============================================================
-- 4. user 级全局状态：一个 (app,user) 一行，键已去掉 user: 前缀
-- ============================================================
create table if not exists `adk_user_state`
(
    `app_name`    varchar(128) character set utf8mb4 collate utf8mb4_0900_bin not null comment 'ADK appName',
    `user_id`     varchar(128) character set utf8mb4 collate utf8mb4_0900_bin not null comment 'ADK userId',
    `state`       longtext                                                    not null comment 'user: 前缀键去掉前缀后的 JSON',
    `version`     bigint unsigned                                             not null default 0 comment '写版本号',
    `create_time` datetime(3)                                                 not null default CURRENT_TIMESTAMP(3) comment '创建时间',
    `update_time` datetime(3)                                                 not null default CURRENT_TIMESTAMP(3) on update CURRENT_TIMESTAMP(3) comment '更新时间',
    primary key (`app_name`, `user_id`)
) engine = InnoDB
  default charset = utf8mb4
  collate = utf8mb4_0900_ai_ci comment = 'ADK 用户级全局状态';

-- ============================================================
-- 5. 存储元数据（建议有，不是 ADK 契约强制）
-- ============================================================
create table if not exists `adk_schema_metadata`
(
    `meta_key`    varchar(128) character set ascii collate ascii_bin           not null comment '元数据键',
    `meta_value`  varchar(1024) character set utf8mb4 collate utf8mb4_0900_bin null comment '元数据值',
    `update_time` datetime(3)                                                  not null default CURRENT_TIMESTAMP(3) on update CURRENT_TIMESTAMP(3) comment '更新时间',
    primary key (`meta_key`)
) engine = InnoDB
  default charset = utf8mb4
  collate = utf8mb4_0900_ai_ci comment = 'ADK Java 持久化元数据';

-- ============================================================
-- 已有库升级（首次执行一次；新库直接执行上面的 create table 即可）
-- ============================================================
-- alter table `adk_session`
--     add column `title` varchar(255) null comment '会话标题；空表示未生成' after `session_id`,
--     add column `title_source` tinyint unsigned not null default 0
--         comment '0-未生成 1-首条用户消息 2-LLM生成 3-用户修改' after `title`,
--     add key `idx_adk_session_title` (`app_name`, `user_id`, `title`);

-- 可选：为已有会话回填标题（取首条用户消息，截断到 255 字符）
-- update adk_session s
-- set s.title = (
--         select left(json_unquote(json_extract(e.event_json, '$.content.parts[0].text')), 255)
--         from adk_event e
--         where e.app_name = s.app_name
--           and e.user_id = s.user_id
--           and e.session_id = s.session_id
--           and e.author = 'user'
--           and json_extract(e.event_json, '$.content.parts[0].text') is not null
--         order by e.event_seq asc
--         limit 1
--     ),
--     s.title_source = 1
-- where (s.title is null or s.title = '')
--   and exists (
--     select 1
--     from adk_event e
--     where e.app_name = s.app_name
--       and e.user_id = s.user_id
--       and e.session_id = s.session_id
--       and e.author = 'user'
--       and json_extract(e.event_json, '$.content.parts[0].text') is not null
--   );

insert into `adk_schema_metadata` (`meta_key`, `meta_value`)
values ('schema_version', '1'),
       ('event_codec', 'adk-java-jackson-json-1.9'),
       ('event_time_unit', 'epoch_millis'),
       ('state_scope_layout', 'session|app|user')
on duplicate key update `meta_value` = `meta_value`;
