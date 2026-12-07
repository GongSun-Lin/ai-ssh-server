package cn.csl.infrastructure.adapter.port.ssh;

import cn.csl.domain.ssh.adapter.port.ITerminalSessionPort;
import cn.csl.types.exception.BusinessException;
import com.jcraft.jsch.ChannelShell;
import com.jcraft.jsch.Session;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 终端会话管理器
 * 基础设施层实现，管理 Shell 通道的创建、读写、关闭
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TerminalSessionPort implements ITerminalSessionPort {
    private final SshSessionPort sshSessionPort;

    /**
     * Shell prompt 检测用的常见标记
     */
    private static final String[] PROMPT_MARKERS = {"$ ", "# ", "% "};

    /**
     * sessionId -> Shell 通道
     */
    private final Map<String, ChannelShell> channels = new ConcurrentHashMap<>();

    /**
     * sessionId -> 输出流
     */
    private final Map<String, OutputStream> outputStreams = new ConcurrentHashMap<>();

    /**
     * sessionId -> 输入流
     */
    private final Map<String, InputStream> inputStreams = new ConcurrentHashMap<>();

    /**
     * sessionId -> 未读输出缓冲区 （前端轮询消费）
     */
    private final Map<String, StringBuilder> outputBuffers = new ConcurrentHashMap<>();

    /**
     * sessionId -> AI命令缓冲区 （不受前端轮询影响）
     */
    private final Map<String, StringBuilder> aiCommandBuffers = new ConcurrentHashMap<>();

    /**
     * sessionId -> 是否正在执行 AI 命令 （为true时reader写入aiCommandBuffers，否则写入outputBuffers）
     */
    private final Map<String, Boolean> aiCommandMode = new ConcurrentHashMap<>();

    /**
     * sessionId -> 读取线程是否存活
     */
    private final Map<String, Boolean> readerAlive = new ConcurrentHashMap<>();

    /**
     * connectionId -> 当前活跃的 sessionId（一个连接只允许一个终端会话）
     */
    private final Map<String, String> activeConnectionSession = new ConcurrentHashMap<>();
    /**
     * 输入重试次数
     */
    private static final int WRITE_MAX_RETRIES = 2;

    /**
     * 打开终端会话
     *
     * @param connectionId SSH连接ID
     * @param cols         终端列数
     * @param rows         终端行数
     * @return 会话ID
     */
    @Override
    public String openTerminal(String connectionId, int cols, int rows) {
        // 同一 connectionID 只允许一个终端会话，先关闭旧的
        String oldSessionId = activeConnectionSession.get(connectionId);
        if (StringUtils.isNotBlank(oldSessionId)) {
            log.info("关闭旧终端会话以避免重复 connectionId={} oldSessionId={}", connectionId, oldSessionId);
            cleanup(oldSessionId);
        }

        String sessionId = UUID.randomUUID().toString().replace("-", "");

        Session session = sshSessionPort.getSession(connectionId);
        if (session == null || !session.isConnected()) {
            throw new IllegalStateException("SSH会话不可用 connectionId=" + connectionId);
        }

        try {
            ChannelShell channel = (ChannelShell) session.openChannel("shell");
            channel.setPty(true);
            channel.setPtySize(cols, rows, 480, 640);

            InputStream in = channel.getInputStream();
            OutputStream out = channel.getOutputStream();

            channel.connect(5000);

            channels.put(sessionId, channel);
            inputStreams.put(sessionId, in);
            outputStreams.put(sessionId, out);
            outputBuffers.put(sessionId, new StringBuilder());
            activeConnectionSession.put(connectionId, sessionId);

            startOutputReader(sessionId, in);

            // 等待 Shell 首次输出到达 + 额外等待让 MOTD 完整积累
            // 然后消费缓冲区，作为 initialOutput 返回给前端
            // 这样前端不再依赖轮询获取初始输出，彻底解决"有时显示有时不显示"的问题
            StringBuilder buffer = outputBuffers.get(sessionId);
            // 最多等待 3 秒，确保 MOTD 完整积累
            long waitDeadline = System.currentTimeMillis() + 3000;
            // 阶段1：等首数据到达
            while (System.currentTimeMillis() < waitDeadline) {
                synchronized (buffer) {
                    if (!buffer.isEmpty()) {
                        break;
                    }
                }
                Thread.sleep(30);
            }
            // 阶段2：额外等 200ms 让 MOTD/prompt 完整到达
            Thread.sleep(200);

            log.info("终端会话打开成功 sessionId={} connectionId={}", sessionId, connectionId);
            return sessionId;
        } catch (Exception e) {
            log.error("打开终端会话失败 connectionId={}", connectionId, e);
            cleanup(sessionId);
            throw new RuntimeException("打开终端失败: " + e.getMessage(), e);
        }
    }

    /**
     * 写入命令到终端
     *
     * @param sessionId 会话ID
     * @param command   命令内容
     */
    @Override
    public void write(String sessionId, String command) {
        OutputStream out = outputStreams.get(sessionId);
        if (out == null) {
            throw new IllegalArgumentException("终端会话不存在或已关闭 sessionId=" + sessionId);
        }

        IOException lastError = null;

        for (int attempt = 1; attempt <= WRITE_MAX_RETRIES; attempt++) {
            try {
                out.write(command.getBytes(StandardCharsets.UTF_8));
                out.flush();
                // 成功
                return;
            } catch (IOException e) {
                lastError = e;
                log.warn("写入终端失败 (attempt={}/{}) sessionId={} reason={}",
                        attempt, WRITE_MAX_RETRIES, sessionId, e.getMessage());
                // 达到最大重试次数
                if (attempt == WRITE_MAX_RETRIES) {
                    break;
                }
                //短暂等待后重试
                try {
                    Thread.sleep(50);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        log.error("写入终端失败 (已重试 {} 次) sessionId={}", WRITE_MAX_RETRIES, sessionId, lastError);
        throw new RuntimeException("写入终端失败: " + lastError.getMessage(), lastError);
    }

    /**
     * 执行命令并等待输出完成（用于 AI 工具调用）
     * <p>
     * 写入命令 + 换行符，等待 Shell prompt 重新出现后返回完整输出。
     * 与 write+read 不同，此方法会阻塞等待命令执行完成。
     *
     * @param sessionId 会话ID
     * @param command   命令内容（不含换行符）
     * @param timeoutMs 超时时间（毫秒）
     * @return 命令执行后的完整终端输出
     */
    @Override
    public String executeCommandAndWait(String sessionId, String command, long timeoutMs) {
        StringBuilder frontBuffer = outputBuffers.get(sessionId);
        if (frontBuffer == null) {
            throw new BusinessException("终端会话不存在或已关闭 sessionId=" + sessionId);
        }

        // 创建或获取 AI 命令独立缓冲区
        StringBuilder aiBuffer = aiCommandBuffers.computeIfAbsent(sessionId, k -> new StringBuilder());

        // 1.切换到 AI 命令模式
        aiCommandMode.put(sessionId, true);
        synchronized (aiBuffer) {
            // 清空 AI 命令缓冲区
            aiBuffer.setLength(0);
        }

        synchronized (frontBuffer) {
            // 清空终端输出缓冲区
            frontBuffer.setLength(0);
        }

        try {
            // 2.写入命令 + 换行符
            String fullCommand = command.endsWith("\n") ? command : command + "\n";
            try {
                OutputStream out = outputStreams.get(sessionId);
                if (out == null) {
                    throw new BusinessException("终端会话不存在或已关闭 sessionId=" + sessionId);
                }
                out.write(fullCommand.getBytes(StandardCharsets.UTF_8));
                out.flush();
            } catch (IOException e) {
                throw new BusinessException("写入终端失败：" + e.getMessage(), e);
            }
            log.info("[executeCommandAndWait] 命令已写入 sessionId={} command={}", sessionId, command);

            // 3.等待输出稳定：按“输出长度是否还在增长”判断，而不是“缓冲区是否为空”
            //    缓冲区在循环结束后才清空，若按 isEmpty 判断会永远判为“有新数据”，只能等满 timeout
            long deadline = System.currentTimeMillis() + timeoutMs;
            int stableCount = 0;
            int lastLength = -1;
            final int STABLE_THRESHOLD = 3; // 连续 3 次（约 300ms）无新增输出认为输出完成
            final long POLL_INTERVAL = 100; // 轮询间隔 ms

            while (System.currentTimeMillis() < deadline) {
                synchronized (aiBuffer) {
                    int length = aiBuffer.length();
                    if (length != lastLength) {
                        // 仍有新增输出，重置稳定计数
                        lastLength = length;
                        stableCount = 0;
                    } else {
                        stableCount++;
                    }

                    // 输出已稳定：命中 prompt 立即结束；长时间无 prompt 则兜底结束
                    if (stableCount >= STABLE_THRESHOLD) {
                        String output = aiBuffer.toString();
                        if (containsPrompt(output)) {
                            log.info("[executeCommandAndWait] 输出稳定(检测到prompt) sessionId={} outputLength={}",
                                    sessionId, output.length());
                            break;
                        }
                        if (stableCount >= STABLE_THRESHOLD * 3) {
                            log.info("[executeCommandAndWait] 输出稳定(无prompt超时) sessionId={}", sessionId);
                            break;
                        }
                    }

                    // 阻塞等待新数据（reader 线程 notifyAll）或 100ms 轮询超时
                    try {
                        aiBuffer.wait(POLL_INTERVAL);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }

            // 4. 收集最终结果
            String result;
            synchronized (aiBuffer) {
                result = aiBuffer.toString();
                aiBuffer.setLength(0);
            }
            // 5.清理输出
            result = cleanCommandOutput(result, command);

            log.info("[executeCommandAndWait] 完成 sessionId={} resultLength={} resultPreview={}",
                    sessionId, result.length(),
                    result.length() > 200 ? result.substring(0, 200) + "..." : result);
            return result;
        } finally {
            // 6. 切换回正常模式
            aiCommandMode.put(sessionId, false);
        }
    }

    /**
     * 读取终端输出
     *
     * @param sessionId 会话ID
     * @return 终端输出内容
     */
    @Override
    public String read(String sessionId) {
        StringBuilder buffer = outputBuffers.get(sessionId);
        if (buffer == null) {
            throw new IllegalArgumentException("终端会话不存在或已关闭 sessionId=" + sessionId);
        }

        Boolean alive = readerAlive.get(sessionId);
        // 读取线程已退出，检查通道是否真的断开
        if (alive != null && !alive) {
            ChannelShell channel = channels.get(sessionId);
            if (channel == null || !channel.isConnected()) {
                return "\u001b[31m\r\n[连接已断开]\u001b[0m\r\n";
            }
            // 通道活着，尝试重启读取线程
            InputStream in = inputStreams.get(sessionId);
            if (in != null) {
                log.info("尝试重启终端读取线程 sessionId={}", sessionId);
                startOutputReader(sessionId, in);
            }
        }

        // 非阻塞：直接返回缓冲区当前内容，不等
        // 前端轮询本身就是等待机制，不需要后端再等
        synchronized (buffer) {
            if (buffer.isEmpty()) {
                return "";
            }
            String output = buffer.toString();
            // 读完后清空缓冲区
            buffer.setLength(0);
            return output;
        }
    }

    /**
     * 调整终端大小
     *
     * @param sessionId 会话ID
     * @param cols      新的列数
     * @param rows      新的行数
     */
    @Override
    public void resize(String sessionId, int cols, int rows) {
        ChannelShell channel = channels.get(sessionId);
        if (channel == null || !channel.isConnected()) {
            throw new IllegalArgumentException("终端会话不存在或已关闭 sessionId=" + sessionId);
        }

        try {
            channel.setPtySize(cols, rows, 480, 640);
            log.debug("终端大小已调整 sessionId={} {}x{}", sessionId, cols, rows);
        } catch (Exception e) {
            log.error("调整终端大小失败 sessionId={}", sessionId, e);
            throw new RuntimeException("调整终端大小失败: " + e.getMessage(), e);
        }
    }

    /**
     * 关闭终端会话
     *
     * @param sessionId 会话ID
     */
    @Override
    public void closeSession(String sessionId) {
        log.info("关闭终端会话 sessionId={}", sessionId);
        cleanup(sessionId);
    }

    /**
     * 检查会话是否存在
     *
     * @param sessionId 会话ID
     * @return 是否存在
     */
    @Override
    public boolean sessionExists(String sessionId) {
        ChannelShell channel = channels.get(sessionId);
        return channel != null && channel.isConnected();
    }

    /**
     * 清理命令输出：
     * - 去除第一行命令回显
     * - 去除末尾 prompt 行
     * - 去除 ANSI 控制序列
     */
    private String cleanCommandOutput(String output, String command) {
        if (StringUtils.isBlank(output)) {
            return "";
        }

        // 去除 ANSI 转义序列
        String cleaned = output.replaceAll("\u001b\\[[0-9;]*[a-zA-Z]", "");
        // 去除回车符
        cleaned = cleaned.replace("\r", "");

        // 按行分割
        String[] lines = cleaned.split("\n");
        java.util.List<String> resultLines = new java.util.ArrayList<>();

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmedLine = line.trim();

            // 跳过空行
            if (trimmedLine.isEmpty()) {
                continue;
            }

            // 跳过第一行如果是命令回显
            if (resultLines.isEmpty() && isCommandEcho(trimmedLine, command)) {
                continue;
            }

            // 跳过末尾 prompt 行
            if (i == lines.length - 1 && isPromptLine(trimmedLine)) {
                continue;
            }

            resultLines.add(line);
        }

        return String.join("\n", resultLines).trim();
    }

    /**
     * 判断是否为命令回显行
     */
    private boolean isCommandEcho(String line, String command) {
        String cmd = command.trim();
        // 精确匹配或前缀匹配（Shell 有时会加 prompt 前缀）
        if (line.equals(cmd)) {
            return true;
        }
        // 处理带 prompt 前缀的情况，如 "ubuntu@host:~$ cat /etc/os-release"
        if (line.endsWith(cmd)) {
            return true;
        }
        // 命令很短时只做精确匹配，避免误杀
        return cmd.length() > 10 && line.contains(cmd);
    }

    /**
     * 判断是否为 prompt 行（如 "ubuntu@VM-0-7-ubuntu:~$"）
     */
    private boolean isPromptLine(String line) {
        for (String marker : PROMPT_MARKERS) {
            if (line.endsWith(marker.trim())) {
                return true;
            }
        }
        // 匹配 user@host:dir$ 格式
        if (line.matches(".*@.*:[^$]*\\$\\s*$")) {
            return true;
        }
        return line.matches(".*@.*:[^#]*#\\s*$");
    }


    /**
     * 检查输出末尾是否已回到 Shell prompt
     * <p>只看最后一个非空行，避免把命令输出中偶然出现的 "$ "/"# " 误判为 prompt。</p>
     */
    private boolean containsPrompt(String output) {
        if (StringUtils.isBlank(output)) {
            return false;
        }
        String cleaned = output.replaceAll("\u001b\\[[0-9;]*[a-zA-Z]", "").replace("\r", "");
        String[] lines = cleaned.split("\n");
        for (int i = lines.length - 1; i >= 0; i--) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            // "$ " / "# " / "% "（允许结尾无空格）
            for (String marker : PROMPT_MARKERS) {
                if (line.endsWith(marker.trim())) {
                    return true;
                }
            }
            // 兜底匹配 user@host:~$ / [root@host ~]# 等常见格式
            return line.matches(".*@[^\\s]*.*[$#%]$");
        }
        return false;
    }

    /**
     * 启动输出读取线程
     * SocketTimeoutException 时继续循环（不是真正的断连），
     * 只有 EOF（-1）或真正的 IOException 才退出
     */
    private void startOutputReader(String sessionId, InputStream in) {
        readerAlive.put(sessionId, true);
        Thread reader = new Thread(() -> {
            byte[] buf = new byte[4096];
            try {
                int len;
                while ((len = in.read(buf)) != -1) {
                    String text = new String(buf, 0, len, StandardCharsets.UTF_8);
                    // 根据模式决定写入哪个缓冲区
                    Boolean aiMode = aiCommandMode.get(sessionId);
                    if (Boolean.TRUE.equals(aiMode)) {
                        // AI 命令模式：写入独立缓冲区
                        StringBuilder aiBuffer = aiCommandBuffers.get(sessionId);
                        if (aiBuffer != null) {
                            synchronized (aiBuffer) {
                                aiBuffer.append(text);
                                // 通知等待的 executeCommandAndWait
                                aiBuffer.notifyAll();
                            }
                        }
                        // 同时也写入前端缓冲区，让前端能看到命令回显
                        StringBuilder frontBuffer = outputBuffers.get(sessionId);
                        if (frontBuffer != null) {
                            synchronized (frontBuffer) {
                                frontBuffer.append(text);
                            }
                        }
                    } else {
                        // 正常模式：写入前端缓冲区
                        StringBuilder buffer = outputBuffers.get(sessionId);
                        if (buffer != null) {
                            synchronized (buffer) {
                                buffer.append(text);
                            }
                        }
                    }
                }
                // in.read() 返回 -1，说明 shell channel EOF
                log.warn("终端 Shell Channel EOF sessionId={}", sessionId);
            } catch (java.net.SocketTimeoutException e) {
                // SocketTimeout 不是断连，重试即可——但实际不应到这里了（setTimeout(0)）
                // 保留作为防御性处理
                log.debug("终端读取超时（非断连），继续读取 sessionId={}", sessionId);
                InputStream inRef = inputStreams.get(sessionId);
                if (inRef != null) {
                    startOutputReader(sessionId, inRef);
                }
                return; // 当前线程退出，新线程已接替
            } catch (IOException e) {
                ChannelShell ch = channels.get(sessionId);
                // channel 还活着说明不是真正的断连，可能是临时 I/O 问题，尝试重启
                if (ch != null && ch.isConnected()) {
                    log.warn("终端读取I/O异常但channel仍连接，重启reader sessionId={} reason={}", sessionId, e.getMessage());
                    InputStream inRef = inputStreams.get(sessionId);
                    if (inRef != null) {
                        startOutputReader(sessionId, inRef);
                    }
                    return;
                }
                log.debug("终端输出读取异常 sessionId={} reason={}", sessionId, e.getMessage());
            } finally {
                readerAlive.put(sessionId, false);

                // 诊断：为什么线程退出了？
                ChannelShell ch = channels.get(sessionId);
                boolean channelConnected = ch != null && ch.isConnected();
                boolean channelClosed = ch != null && ch.isClosed();
                log.warn("终端输出读取线程退出 sessionId={} channelConnected={} channelClosed={}",
                        sessionId, channelConnected, channelClosed);

                // 通知等待中的 read() 方法：线程已退出，不再有数据
                StringBuilder buffer = outputBuffers.get(sessionId);
                if (buffer != null) {
                    synchronized (buffer) {
                        buffer.notifyAll();
                    }
                }
            }
        }, "terminal-reader-" + sessionId);
        reader.setDaemon(true);
        reader.start();
    }

    /**
     * 清理资源
     */
    private void cleanup(String sessionId) {
        // 清理 connectionId -> sessionId 映射
        activeConnectionSession.entrySet().removeIf(e -> sessionId.equals(e.getValue()));

        try {
            OutputStream out = outputStreams.remove(sessionId);
            if (out != null) {
                out.close();
            }
        } catch (IOException ignored) {
        }

        try {
            InputStream in = inputStreams.remove(sessionId);
            if (in != null) {
                in.close();
            }
        } catch (IOException ignored) {
        }

        ChannelShell channel = channels.remove(sessionId);
        if (channel != null && channel.isConnected()) {
            channel.disconnect();
        }

        outputBuffers.remove(sessionId);
        readerAlive.remove(sessionId);
    }
}