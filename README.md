# 运维助手（WaLiSSH Server）

SSH 智能运维助手的服务端。本文仅说明构建与启动方式。

## 1. 环境要求

| 组件 | 要求 |
| --- | --- |
| JDK | 17 及以上 |
| Maven | 3.9 及以上 |
| MySQL | 8.0 及以上 |
| Redis | 6.0 及以上 |
| DeepSeek API Key | 对话功能必需 |

RAG 向量检索属于可选能力，构建运维助手时可以关闭（见第 3 步）。

## 2. 初始化数据库

```bash
mysql -uroot -p < docs/dev-ops/mysql/sql/1-2-ssh-db.sql
mysql -uroot -p < docs/dev-ops/mysql/sql/lasting-memory.sql
```

- `1-2-ssh-db.sql`：创建 `walissh` 库以及 SSH 连接相关表
- `lasting-memory.sql`：创建 ADK 会话、事件等持久化表

## 3. 配置

默认配置在 `walissh-server-app/src/main/resources/application-dev.yml`：

- MySQL：`localhost:3306/walissh`，账号 `root/root`
- Redis：`localhost:6379`
- 服务端口：`8101`，context-path：`/api`

推荐通过环境变量覆盖配置，无需修改配置文件：

```bash
export DEEPSEEK_API_KEY=sk-xxxxxxxx        # 必填
export APPLICATION_MYSQL_HOST=127.0.0.1
export APPLICATION_MYSQL_PORT=3306
export APPLICATION_MYSQL_DATABASE=walissh
export APPLICATION_MYSQL_USERNAME=root
export APPLICATION_MYSQL_PASSWORD=root
export APPLICATION_REDIS_HOST=127.0.0.1
export APPLICATION_REDIS_PORT=6379
export RAG_ENABLE=false                    # 未部署 PostgreSQL/pgvector 时关闭
```

Windows 下请使用 `set` 或系统环境变量配置同名变量。

## 4. 构建

在项目根目录执行：

```bash
mvn clean package -DskipTests
```

构建产物为可执行 Jar：

```
walissh-server-app/target/ai-agent-scaffold-app.jar
```

## 5. 启动

```bash
java -jar walissh-server-app/target/ai-agent-scaffold-app.jar
```

启动成功后可访问：

- 接口文档：http://localhost:8101/api/doc.html
- 健康检查：http://localhost:8101/api/actuator/health

## 6.配置自定义智能体
- 在 walissh-server-app/src/main/resources/agent/目录下创建自定义智能体配置文件，随后在 application.yml中引用该文件。
