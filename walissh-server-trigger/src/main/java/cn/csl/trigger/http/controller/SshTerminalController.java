package cn.csl.trigger.http.controller;

import cn.csl.api.ISshTerminalAPI;
import cn.csl.api.dto.request.terminal.TerminalExecRequestDTO;
import cn.csl.api.dto.request.terminal.TerminalOpenRequestDTO;
import cn.csl.api.dto.request.terminal.TerminalResizeRequestDTO;
import cn.csl.api.dto.request.terminal.TerminalWriteRequestDTO;
import cn.csl.api.dto.response.terminal.TerminalExecResponseDTO;
import cn.csl.api.dto.response.terminal.TerminalOpenResponseDTO;
import cn.csl.api.dto.response.terminal.TerminalReadResponseDTO;
import cn.csl.api.response.BaseResponse;
import cn.csl.api.response.ResultUtils;
import cn.csl.domain.ssh.model.entity.TerminalSessionEntity;
import cn.csl.domain.ssh.service.ISshTerminalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/v1/ssh/terminal")
@RequiredArgsConstructor
public class SshTerminalController implements ISshTerminalAPI {
    private final ISshTerminalService sshTerminalService;

    /**
     * 打开终端会话
     *
     * @param requestDTO
     */
    @Override
    @PostMapping("/open")
    public BaseResponse<TerminalOpenResponseDTO> openTerminal(@RequestBody TerminalOpenRequestDTO requestDTO) {
        log.info("打开终端会话 connectionId={}", requestDTO.getConnectionId());

        int cols = requestDTO.getCols() != null ? requestDTO.getCols() : 120;
        int rows = requestDTO.getRows() != null ? requestDTO.getRows() : 24;

        TerminalSessionEntity entity = sshTerminalService.openTerminal(
                requestDTO.getConnectionId(), cols, rows);


        // 等待 MOTD 积累完后 drain 缓冲区，作为 initialOutput 返回
        // 这样前端不依赖轮询获取初始输出，避免时序问题导致"有时显示有时不显示"
        String initialOutput = waitForInitialOutput(entity.getSessionId(), 2000);

        TerminalOpenResponseDTO response = TerminalOpenResponseDTO.builder()
                .sessionId(entity.getSessionId())
                .connectionId(entity.getConnectionId())
                .initialOutput(initialOutput)
                .build();

        return ResultUtils.success(response);
    }

    /**
     * 执行命令并获取输出
     *
     * @param requestDTO
     */
    @Override
    @PostMapping("/exec")
    public BaseResponse<TerminalExecResponseDTO> execCommand(@RequestBody TerminalExecRequestDTO requestDTO) {
        String output = sshTerminalService.executeCommand(
                requestDTO.getSessionId(), requestDTO.getCommand());

        TerminalExecResponseDTO response = TerminalExecResponseDTO.builder()
                .output(output)
                .build();

        return ResultUtils.success(response);
    }

    /**
     * 向终端写入原始输入（按键、粘贴等）
     *
     * @param requestDTO
     */
    @Override
    @PostMapping("/write")
    public BaseResponse<Void> writeToTerminal(@RequestBody TerminalWriteRequestDTO requestDTO) {
        sshTerminalService.writeTerminal(requestDTO.getSessionId(), requestDTO.getInput());
        return ResultUtils.success();
    }

    /**
     * 从终端读取输出数据
     *
     * @param sessionId
     */
    @Override
    @GetMapping("/read")
    public BaseResponse<TerminalReadResponseDTO> readFromTerminal(@RequestParam("sessionId") String sessionId) {
        String output = sshTerminalService.readTerminal(sessionId);
        TerminalReadResponseDTO response = TerminalReadResponseDTO.builder()
                .output(output != null ? output : "")
                .build();
        return ResultUtils.success(response);
    }

    /**
     * 调整终端窗口大小
     *
     * @param requestDTO
     */
    @Override
    @PostMapping("/resize")
    public BaseResponse<Void> resizeTerminal(@RequestBody TerminalResizeRequestDTO requestDTO) {
        sshTerminalService.resizeTerminal(
                requestDTO.getSessionId(), requestDTO.getCols(), requestDTO.getRows());
        return ResultUtils.success();
    }

    /**
     * 关闭终端会话
     *
     * @param sessionId
     */
    @Override
    @PostMapping("/close")
    public BaseResponse<Void> closeTerminal(@RequestParam("sessionId") String sessionId) {
        log.info("关闭终端会话 sessionId={}", sessionId);
        sshTerminalService.closeTerminal(sessionId);
        return ResultUtils.success();
    }


    /**
     * 等待并收集 Shell 初始输出（Last login + MOTD + prompt）
     * openTerminal 已等首数据+200ms，这里只需 drain 缓冲区
     * 不做换行符转换，xterm.js 自己处理 \r 和 \n
     */
    private String waitForInitialOutput(String sessionId, long timeoutMs) {
        // drain 缓冲区：openTerminal 已等待首数据+200ms，MOTD 应该已完整
        String output = sshTerminalService.readTerminal(sessionId);
        if (output == null || output.isEmpty()) {
            return "";
        }

        // 额外 drain 一次，确保残余数据也拿到
        try {
            Thread.sleep(50);
        } catch (InterruptedException ignored) {
        }
        String more = sshTerminalService.readTerminal(sessionId);
        if (more != null && !more.isEmpty()) {
            output += more;
        }

        return output;
    }
}