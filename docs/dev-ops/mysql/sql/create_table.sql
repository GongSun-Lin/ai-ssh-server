# 数据库初始化

-- 创建库
create database if not exists `my_db`
    default character set utf8mb4
    collate utf8mb4_0900_ai_ci;


-- 切换库
use `my_db`;

-- 用户表
create table if not exists `user`
(
    id              bigint unsigned                                           not null comment '主键（雪花 ID）',
    account         varchar(256)                                              not null comment '账号',
    password        char(60) character set ascii collate ascii_bin            not null comment '密码（BCrypt 密文，固定 60 字符，盐值内嵌）',
    user_name       varchar(64)                                               null comment '用户昵称',
    gender          tinyint unsigned default 0                                null comment '用户性别 0-女 1-男 2-未知',
    avatar          varchar(512)                                              null comment '用户头像 URL',
    profile         varchar(512)                                              null comment '用户简介',
    tags            varchar(1024)                                             null comment '标签列表（json 数组）',
    phone           varchar(20) character set ascii collate ascii_general_ci  null comment '手机号，国际格式最长 15 位',
    email           varchar(254) character set ascii collate ascii_general_ci null comment '邮箱，RFC 5321 上限 254',
    role            tinyint unsigned default 2                                not null comment '用户角色：super_admin-0 admin-1 user-2 vip-3',
    status          tinyint unsigned default 0                                not null comment '用户状态：normal-0 banned-1',
    last_login_time datetime(3)                                               null comment '最后登录时间',
    last_login_ip   varchar(45)                                               null comment '最后登录 IP',
    edit_time       datetime(3)      default CURRENT_TIMESTAMP(3)             not null comment '编辑时间',
    create_time     datetime(3)      default CURRENT_TIMESTAMP(3)             not null comment '创建时间',
    update_time     datetime(3)      default CURRENT_TIMESTAMP(3)             not null on update CURRENT_TIMESTAMP(3) comment '更新时间',
    is_delete       tinyint unsigned default 0                                not null comment '是否删除 0-未删除 1-已删除',
    active_phone    varchar(20) character set ascii collate ascii_general_ci generated always as (if(is_delete = 0, phone, null)) stored comment '未删除时为用户的手机号，逻辑删除后为 NULL（仅用于唯一约束）',
    active_email    varchar(254) character set ascii collate ascii_general_ci generated always as (if(is_delete = 0, email, null)) stored comment '未删除时为用户的邮箱，逻辑删除后为 NULL（仅用于唯一约束）',
    primary key (id),
    unique key uk_account (account),
    unique key uk_activePhone (active_phone),
    unique key uk_activeEmail (active_email),
    key idx_phone (phone),
    key idx_email (email),
    key idx_user_name (user_name),
    key idx_delete_createTime (is_delete, create_time),
    constraint ck_user_gender check (gender in (0, 1, 2)),
    constraint ck_user_status check (status in (0, 1)),
    constraint ck_user_isDelete check (is_delete in (0, 1))
) comment '用户表' collate = utf8mb4_unicode_ci;