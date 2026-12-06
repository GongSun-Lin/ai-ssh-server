package cn.csl.api;


import cn.csl.api.dto.request.ssh.SshConnectionRequestDTO;
import cn.csl.api.dto.response.ssh.SshConnectionResponseDTO;
import cn.csl.api.response.BaseResponse;

import java.util.List;

/**
 * SSH连接服务远程接口
 */
public interface ISshConnectionAPI {

    /**
     * 创建SSH连接
     */
    BaseResponse<SshConnectionResponseDTO> createConnection(SshConnectionRequestDTO requestDTO);

    /**
     * 更新SSH连接
     */
    BaseResponse<SshConnectionResponseDTO> updateConnection(SshConnectionRequestDTO requestDTO);

    /**
     * 删除SSH连接
     */
    BaseResponse<Void> deleteConnection(String connectionId);

    /**
     * 查询单个连接
     */
    BaseResponse<SshConnectionResponseDTO> getConnection(String connectionId);

    /**
     * 查询用户的所有连接
     */
    BaseResponse<List<SshConnectionResponseDTO>> getConnectionList(String userId);

    /**
     * 建立SSH连接
     */
    BaseResponse<Void> connect(String connectionId);

    /**
     * 断开SSH连接
     */
    BaseResponse<Void> disconnect(String connectionId);

}
