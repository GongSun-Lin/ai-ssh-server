package cn.csl.domain.agent.model.valobj;

import cn.csl.domain.agent.model.valobj.enums.McpApiKeyLocation;
import cn.csl.domain.agent.model.valobj.enums.RagMode;
import cn.csl.domain.agent.model.valobj.enums.ThinkingLevel;
import cn.csl.domain.agent.model.valobj.enums.ToolSkillsType;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * @Author 陈世流
 * @Date 2026/11/26 09:13
 * @Description: 智能体配置表 值对象
 */
@Data
public class AiAgentConfigTableVO {
    /**
     * 应用名称
     */
    private String appName;

    /**
     * 智能体基础配置
     */
    private Agent agent;

    /**
     * 模块配置
     */
    private Module module;

    /**
     * 智能体
     */
    @Data
    public static class Agent {
        /**
         * 智能体 ID
         */
        private String agentId;
        /**
         * 智能体名称
         */
        private String agentName;
        /**
         * 智能体描述
         */
        private String agentDesc;
    }

    /**
     * 智能体模块配置
     */
    @Data
    public static class Module {
        /**
         * AI API配置
         */
        private AiApi aiApi;
        /**
         * 模型配置
         */
        private ChatModel chatModel;
        /**
         * 智能体列表
         */
        private List<Agent> agents;
        /**
         * 智能体工作流列表
         */
        private List<AgentWorkflow> agentWorkflows;
        /**
         * 运行器配置
         */
        private Runner runner;

        /**
         * AI API 配置 参考：{@link com.openai.client.OpenAIClient}
         */
        @Data
        public static class AiApi {
            /**
             * 基础地址
             */
            private String baseUrl;
            /**
             * API 密钥
             */
            private String apiKey;
            /**
             * 对话路径
             */
            private String completionsPath = "/v1/chat/completions";
            /**
             * 向量路径
             */
            private String embeddingsPath = "/v1/embeddings";
        }

        /**
         * 模型配置
         */
        @Data
        public static class ChatModel {
            /**
             * 模型名称
             */
            private String modelName;

            /**
             * 思考强度等级。
             *
             * <p>不配置时使用服务端默认（DeepSeek 默认开启思考，强度 high）；
             * 配置为 disabled 时关闭思考，此时不会发送 reasoning_effort，
             * 而是通过 thinking.type=disabled 下发。</p>
             */
            private ThinkingLevel thinkingLevel = ThinkingLevel.HIGH;

            /**
             * 工具MCP配置列表
             */
            private List<ToolMcp> toolMcpList;

            /**
             * 工具 skills 配置列表
             */
            private List<ToolSkills> toolSkillsList;

            /**
             * 工具 ADK 配置列表
             */
            private List<ToolAdk> toolAdkList;

            /**
             * 其他工具配置
             */
            private OtherTool otherTool;

            /**
             * Rag 配置
             */
            private Rag rag;

            /**
             * 工具 MCP 配置
             */
            @Data
            public static class ToolMcp {
                private SSEServerParameters sse;
                private StdioServerParameters stdio;
                private LocalServerParameters local;

                /**
                 * 调用该 MCP 服务提供的工具时，需要忽略的工具参数名。
                 *
                 * <p>部分 MCP 服务会声明一些可选参数，但当前账号/应用没有对应权限，
                 * 而大模型可能会自动填充这些参数，导致服务端返回鉴权类错误。
                 * 配置后会在大模型返回的工具参数中剔除这些字段。
                 * 例如百度搜索 MCP 有个 model 参数可选，作用是把搜索的结果给模型进行二次总结。
                 * 参数明明是可选的，可是你这里调用的大模型却把这个参数设置上去了，但是这个大模型在百度开放平台不存在或者你的帐号没有这个模型权限
                 * 然后却调用了这个大模型救护导致报错。当前这个 ignoredParameters 属性就用来忽略一些可选的参数，仅在你调用 MCP 出现异常时使用
                 * 否则无需关注。
                 * </p>
                 */
                private List<String> ignoredParameters;

                /**
                 * SSE服务器参数
                 */
                @Data
                public static class SSEServerParameters {
                    /**
                     * 名称
                     */
                    private String name;
                    /**
                     * 基础URI
                     */
                    private String baseUri;
                    /**
                     * SSE端点
                     */
                    private String sseEndpoint;
                    /**
                     * API 密钥 用于认证
                     * <p>非必填项有些 MCP 服务不需要认证</p>
                     */
                    private String apiKey;
                    /**
                     * 鉴权信息的位置：header / query，默认 header
                     */
                    private McpApiKeyLocation apiKeyLocation = McpApiKeyLocation.HEADER;
                    /**
                     * 鉴权位置为 query 时使用的查询参数名，默认 api_key
                     * <p>例如百度地图为 ak</p>
                     */
                    private String apiKeyQueryParam = "api_key";
                    /**
                     * 鉴权前缀
                     * <p>为 null 时按位置取默认值：header 模式为 "Bearer "，query 模式无前缀</p>
                     * <p>配置为空串表示不加任何前缀</p>
                     */
                    private String apiKeyPrefix;
                    /**
                     * 鉴权请求头部名称 只有请求方式为 header 时有效
                     */
                    private String authorizationHeaderName = "Authorization";
                    /**
                     * 请求超时时间
                     */
                    private Integer requestTimeout = 3000;
                }

                /**
                 * Stdio服务器参数 支持 Node / JS 包、本地 jar、Python命令、Go/Rust/C++ 等语言编写好的可执行文件
                 */
                @Data
                public static class StdioServerParameters {
                    /**
                     * 名称
                     */
                    private String name;
                    /**
                     * 请求超时时间
                     */
                    private Integer requestTimeout = 3000;
                    /**
                     * 服务器参数
                     */
                    private ServerParameters serverParameters;

                    @Data
                    public static class ServerParameters {
                        /**
                         * 命令
                         */
                        private String command;
                        /**
                         * 参数列表
                         */
                        private List<String> args;
                        /**
                         * 环境变量
                         */
                        private Map<String, String> env;

                    }
                }

                /**
                 * 本地工具参数
                 */
                @Data
                public static class LocalServerParameters {
                    /**
                     * 工具服务 Bean 名称
                     */
                    private String name;
                }
            }

            /**
             * 工具 skills 配置
             */
            @Data
            public static class ToolSkills {
                /**
                 * 类型: directory、resource
                 */
                private ToolSkillsType type = ToolSkillsType.DIRECTORY;
                /**
                 * 路径
                 */
                private String path;

            }

            /**
             * Tool ADK 配置，谷歌原生工具。
             */
            @Data
            public static class ToolAdk {
                /**
                 * 工具实例 Bean 名称，默认为工具名称
                 */
                private String adkToolInstanceName;
                /**
                 * 工具名称列表
                 */
                private List<String> toolNames;
            }

            /**
             * 其他工具配置。
             *
             * <p><b>默认全部关闭，按 Agent 形态开启。</b></p>
             * <ul>
             *   <li><b>文件/代码/工作区类 Agent</b>（Claude Code、DeepSeek Harness、代码助手、
             *       沙箱代码解释器）：可开启 fileSystemTools / grepTool / globTool / listDirectoryTool；
             *       shellTool 只能在 Docker/沙箱等隔离环境中开启，禁止把宿主机 Shell 暴露给公网用户。</li>
             *   <li><b>普通网页问答 Agent</b>：一般不需要 fileSystemTools / grepTool / globTool / shellTool，
             *       避免模型读写服务器文件或执行命令；用户上传文件应走平台的文件/知识库能力。</li>
             *   <li><b>todoWriteTool</b>：只记录任务进度，不触碰系统资源，问答和工作区 Agent 都可开启。</li>
             *   <li><b>autoMemoryTool</b>：跨会话记忆，属于 Agent 自身数据，不是用户工作区工具；
             *       建议配置 memoriesRoot，代码会按 {memoriesRoot}/{agentId}/{userId} 自动隔离；
             *       单用户/本地模式也可以配置固定的 memoriesDir。</li>
             *   <li><b>toolCallListeners</b>：不是工具，而是 ToolCallback 装饰器，
             *       用于记录工具名、入参、结果、耗时和异常。</li>
             *   <li><b>shellCleanEnvironment / shellEnvironment</b>：Shell 子进程默认继承
             *       JVM 环境变量（可能包含 API Key、数据库密码）。开启 cleanEnvironment 后
             *       只保留 shellEnvironment 中显式配置的变量，生产环境建议开启并补充
             *       PATH、HOME、LANG 等命令执行必需变量。</li>
             *   <li><b>subagentTool / subagentDefinitions / subagentSkillsDirectories</b>：
             *       注册 Claude 风格的 Task / TaskOutput 子代理工具。开启后主包内置的
             *       general-purpose、Explore、Plan、Bash 四个子代理会自动可用；
             *       subagentDefinitions 可追加自定义 markdown 定义。</li>
             * </ul>
             *
             * <p><b>目录隔离：</b>配置 workspaceRoot 后，文件/搜索/Shell 工具会按
             * {workspaceRoot}/{agentId}/{userId}/{sessionId} 为每个会话创建独立工作区；
             * 未配置时退回 workspace（所有会话共享，仅适合单用户/本地测试）；
             * 两者都为空则不限制目录。多租户/公网场景请务必配置 workspaceRoot，并配合沙箱隔离 Shell。</p>
             *
             * <p><b>AutoMemory 提示词：</b>开启 autoMemoryTool 后，代码会自动注入 spring-ai-agent-utils-0.14.0.jar
             * classpath:/prompt/AUTO_MEMORY_TOOLS_SYSTEM_PROMPT.md，并把其中的记忆根目录占位符
             * 替换成当前 userId 对应的真实目录，无需手工拼接。</p>
             *
             * <p>注意：AutoMemoryTools 是纯文件工具，可以和 ADK session 共存；
             * AutoMemoryToolsAdvisor / CrossSessionRecallTools / AutoDream* 依赖 Spring AI 的
             * ChatClient / SessionService，与 ADK 的会话体系不通用，不能直接混用。</p>
             */
            @Data
            public static class OtherTool {
                /**
                 * 固定工作目录。未配置 workspaceRoot 时使用；两者都为空则不限制目录
                 */
                private String workspace;
                /**
                 * 每会话工作区根目录。配置后文件/搜索/Shell 工具使用
                 * {workspaceRoot}/{agentId}/{userId}/{sessionId} 作为工作目录
                 */
                private String workspaceRoot;
                /**
                 * 每用户记忆根目录。配置后 AutoMemory 使用
                 * {memoriesRoot}/{agentId}/{userId}
                 */
                private String memoriesRoot;
                /**
                 * 固定记忆目录（单用户/本地模式），memoriesRoot 为空时使用
                 */
                private String memoriesDir;
                /**
                 * 是否开启跨会话记忆工具（AutoMemoryTools）；
                 * 需要配合 memoriesRoot（推荐）或 memoriesDir 使用
                 */
                private boolean autoMemoryTool = false;
                /**
                 * 是否开启文件系统工具
                 */
                private boolean fileSystemTools = false;
                /**
                 * 是否开启 grep 工具
                 */
                private boolean grepTool = false;
                /**
                 * 是否开启 Glob 工具
                 */
                private boolean globTool = false;
                /**
                 * 是否开启 Shell 工具
                 */
                private boolean shellTool = false;
                /**
                 * 是否开启目录列表工具
                 */
                private boolean listDirectoryTool = false;
                /**
                 * 是否开启工具调用监听器（ToolCallListeners 装饰器，不是工具）
                 */
                private boolean toolCallListeners = false;
                /**
                 * 是否开启长任务进度工具（TodoWrite）
                 */
                private boolean todoWriteTool = false;
                /**
                 * 是否清空 Shell 子进程从 JVM 继承的环境变量。
                 *
                 * <p>开启后只保留 {@link #shellEnvironment} 中显式配置的变量，
                 * 避免模型生成的命令读取 DEEPSEEK_API_KEY、数据库密码等敏感环境变量。
                 * 默认 false 兼容既有命令；生产环境建议设为 true，并显式配置
                 * PATH、HOME、LANG 等命令执行必需变量。</p>
                 */
                private boolean shellCleanEnvironment = false;
                /**
                 * Shell 子进程显式环境变量。
                 *
                 * <p>仅在 {@link #shellCleanEnvironment} 为 true 时用于保留 PATH、HOME 等
                 * 命令执行必需变量；为 false 时这些变量会追加到继承的环境变量上。</p>
                 */
                private Map<String, String> shellEnvironment;
                /**
                 * 是否注册 Claude 风格 Task / TaskOutput 子代理工具。
                 *
                 * <p>开启后主包内置的 general-purpose、Explore、Plan、Bash 四个子代理
                 * 会自动可用；子代理通过 Spring AI ChatClient 执行，不经过 ADK Runner，
                 * 因此不会触发 ADK 插件和 RAG always/hybrid 的预检索回调。</p>
                 */
                private boolean subagentTool = false;
                /**
                 * 自定义子代理定义文件（classpath:/... 或绝对路径）。
                 *
                 * <p>格式与 Claude Code 的 subagent markdown 一致（YAML frontmatter +
                 * 正文），为空时只使用主包内置的四个子代理定义。</p>
                 *
                 * <p>注意：非 Anthropic provider（如 DeepSeek）下 frontmatter 的 model
                 * 建议留空，不要使用 opus / haiku / sonnet 等 Anthropic 模型别名。</p>
                 */
                private List<String> subagentDefinitions;
                /**
                 * 子代理启动时预加载的 skills 目录。
                 *
                 * <p>子代理 frontmatter 中 skills 指定的技能会把完整技能内容注入
                 * 子代理的系统提示词；不配置则不预加载任何技能。</p>
                 */
                private List<String> subagentSkillsDirectories;
            }

            @Data
            public static class Rag {
                /**
                 * 检索模式：
                 * <ul>
                 *     <li>{@link RagMode#NONE}：不启用 RAG；</li>
                 *     <li>{@link RagMode#TOOL}：注册检索工具，由模型自行决定是否调用；</li>
                 *     <li>{@link RagMode#ALWAYS}：不注册工具，每轮用户提问前自动检索并注入系统提示词；</li>
                 *     <li>{@link RagMode#HYBRID}：先预检索并注入上下文，同时注册受控的补充检索工具。</li>
                 * </ul>
                 */
                private RagMode mode = RagMode.NONE;
                /**
                 * 向量库 Bean 名称（Spring 容器中的 VectorStore Bean）
                 */
                private String vectorStoreName;
                /**
                 * 暴露给模型的工具名（仅 mode=TOOL 时生效）
                 */
                private String toolName = "search_knowledge_base";
                /**
                 * 工具描述，直接影响模型是否调用（仅 mode=TOOL 时生效）
                 */
                private String toolDescription = "检索知识库并返回相关片段";
                /**
                 * 返回条数（TOOL / ALWAYS / HYBRID 的预检索使用）
                 */
                private int topK = 5;
                /**
                 * 相似度阈值（TOOL / ALWAYS / HYBRID 的预检索使用）
                 */
                private double similarityThreshold = 0.7;
                /**
                 * 返回给模型的最大字符数，防止上下文过大
                 */
                private int maxContentLength = 4000;
                /**
                 * 补充检索返回条数（仅 mode=HYBRID 生效）
                 */
                private int supplementTopK = 8;
                /**
                 * 补充检索相似度阈值（仅 mode=HYBRID 生效）；小于 0 表示复用 {@link #similarityThreshold}
                 */
                private double supplementSimilarityThreshold = -1;
                /**
                 * 单次 invocation 内补充检索的最大调用次数（仅 mode=HYBRID 生效）
                 */
                private int maxSupplementCalls = 1;
                /**
                 * 补充检索工具名（仅 mode=HYBRID 生效）
                 */
                private String supplementToolName = "search_knowledge_base_more";
                /**
                 * 补充检索工具描述（仅 mode=HYBRID 生效）
                 */
                private String supplementToolDescription =
                        "补充检索工具。仅当预检索提供的资料不足以回答问题时才调用；不要重复检索已经提供过的内容。";
            }
        }

        /**
         * 智能体配置 (谷歌 ADK) 参考：{@link com.google.adk.agents.LlmAgent}
         */
        @Data
        public static class Agent {
            /**
             * 名称
             */
            private String name;
            /**
             * 指令 系统提示词
             */
            private String instruction;
            /**
             * 描述
             */
            private String description;
            /**
             * 输出键
             */
            private String outputKey;
            /**
             * 当前智能体不使用的工具名列表（如 baidu_search、Bash、Write）。
             *
             * <p>工具仍由 {@link ChatModel} 统一定义和建连，这里只按工具名做选择：
             * 配置后该工具不会注册到当前智能体，也不会传递给它的 Task 子代理；
             * 未配置或配置为空表示不限制。工具名以装配日志中的
             * “智能体[xxx] 最终工具列表”为准。</p>
             *
             * <p>注意：该配置只控制暴露给模型的工具，不会关闭 RAG 的预检索回调
             * （mode=ALWAYS/HYBRID 仍会在模型调用前检索并注入上下文）。</p>
             */
            private List<String> disabledTools;
        }

        /**
         * 智能体工作流 参考：{@link com.google.adk.agents.BaseAgent} 的子类
         */
        @Data
        public static class AgentWorkflow {
            /**
             * 类型；loop、parallel、sequential
             */
            private String type;
            /**
             * 名称
             */
            private String name;
            /**
             * 子智能体列表
             */
            private List<String> subAgents;
            /**
             * 描述
             */
            private String description;
            /**
             * 最大迭代次数 仅 loop 类型有效
             */
            private Integer maxIterations = 3;
        }

        /**
         * 运行器配置 指定运行哪个智能体
         */
        @Data
        public static class Runner {
            /**
             * 运行的智能体名称
             */
            private String agentName;
            /**
             * 插件名称列表
             */
            private List<String> pluginNameList;
        }
    }
}
