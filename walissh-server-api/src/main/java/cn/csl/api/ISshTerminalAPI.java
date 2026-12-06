package cn.csl.api;


import cn.csl.api.dto.request.terminal.TerminalExecRequestDTO;
import cn.csl.api.dto.request.terminal.TerminalOpenRequestDTO;
import cn.csl.api.dto.request.terminal.TerminalResizeRequestDTO;
import cn.csl.api.dto.request.terminal.TerminalWriteRequestDTO;
import cn.csl.api.dto.response.terminal.TerminalExecResponseDTO;
import cn.csl.api.dto.response.terminal.TerminalOpenResponseDTO;
import cn.csl.api.dto.response.terminal.TerminalReadResponseDTO;
import cn.csl.api.response.BaseResponse;

/**
 * SSH 终端服务接口
 * 提供终端会话的打开、读写、调整大小、关闭等操作
 */
public interface ISshTerminalAPI {

    /**
     * 打开终端会话
     */
    BaseResponse<TerminalOpenResponseDTO> openTerminal(TerminalOpenRequestDTO requestDTO);

    /**
     * 执行命令并获取输出
     */
    BaseResponse<TerminalExecResponseDTO> execCommand(TerminalExecRequestDTO requestDTO);

    /**
     * 向终端写入原始输入（按键、粘贴等）
     */
    BaseResponse<Void> writeToTerminal(TerminalWriteRequestDTO requestDTO);

    /**
     * 从终端读取输出数据
     */
    BaseResponse<TerminalReadResponseDTO> readFromTerminal(String sessionId);

    /**
     * 调整终端窗口大小
     */
    BaseResponse<Void> resizeTerminal(TerminalResizeRequestDTO requestDTO);

    /**
     * 关闭终端会话
     */
    BaseResponse<Void> closeTerminal(String sessionId);

}
