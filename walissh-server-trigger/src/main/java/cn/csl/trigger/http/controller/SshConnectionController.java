package cn.csl.trigger.http.controller;

import cn.csl.api.ISshConnectionAPI;
import cn.csl.api.dto.request.ssh.SshConnectionRequestDTO;
import cn.csl.api.dto.response.ssh.SshConnectionResponseDTO;
import cn.csl.api.response.BaseResponse;
import cn.csl.api.response.ResultUtils;
import cn.csl.domain.ssh.model.entity.SshConnectionConfigEntity;
import cn.csl.domain.ssh.model.entity.SshConnectionEntity;
import cn.csl.domain.ssh.model.valobj.enums.SshConnectionStatusEnum;
import cn.csl.domain.ssh.service.ISshConnectionDomainService;
import cn.csl.trigger.http.converter.SshConnectionApiConverter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/v1/ssh")
@RequiredArgsConstructor
public class SshConnectionController implements ISshConnectionAPI {
    private final ISshConnectionDomainService sshConnectionDomainService;
    private final SshConnectionApiConverter sshConnectionApiConverter;

    /**
     * 创建SSH连接
     *
     * @param requestDTO
     */
    @Override
    @PostMapping("/create")
    public BaseResponse<SshConnectionResponseDTO> createConnection(@RequestBody SshConnectionRequestDTO requestDTO) {
        log.info("创建SSH连接name={} host={}", requestDTO.getConnectionName(), requestDTO.getHost());

        SshConnectionEntity entity = sshConnectionApiConverter.toEntity(requestDTO);
        SshConnectionConfigEntity configEntity = sshConnectionApiConverter.toConfigEntity(requestDTO);
        sshConnectionDomainService.createConnection(entity, configEntity);

        return ResultUtils.success(sshConnectionApiConverter.toResponseDTO(entity));
    }

    /**
     * 更新SSH连接
     *
     * @param requestDTO
     */
    @Override
    @PostMapping("/update")
    public BaseResponse<SshConnectionResponseDTO> updateConnection(@RequestBody SshConnectionRequestDTO requestDTO) {
        log.info("更新SSH连接 connectionId={}", requestDTO.getConnectionId());

        // 更新连接
        sshConnectionDomainService.updateConnection(sshConnectionApiConverter.toEntity(requestDTO), sshConnectionApiConverter.toConfigEntity(requestDTO));

        // 查询更新后的完整数据返回
        SshConnectionEntity updated = sshConnectionDomainService.getConnection(requestDTO.getConnectionId());

        return ResultUtils.success(sshConnectionApiConverter.toResponseDTO(updated));
    }

    /**
     * 删除SSH连接
     *
     * @param connectionId
     */
    @Override
    @DeleteMapping("/{connectionId}")
    public BaseResponse<Void> deleteConnection(@PathVariable("connectionId") String connectionId) {
        log.info("删除SSH连接 connectionId={}", connectionId);
        sshConnectionDomainService.deleteConnection(connectionId);
        return ResultUtils.success();
    }

    /**
     * 查询单个连接
     *
     * @param connectionId
     */
    @Override
    @GetMapping("/{connectionId}")
    public BaseResponse<SshConnectionResponseDTO> getConnection(@PathVariable("connectionId") String connectionId) {
        log.info("查询SSH连接 connectionId={}", connectionId);
        SshConnectionEntity entity = sshConnectionDomainService.getConnection(connectionId);

        if (entity == null) {
            return ResultUtils.error("连接不存在！");
        }
        return ResultUtils.success(sshConnectionApiConverter.toResponseDTO(entity));
    }

    /**
     * 查询用户的所有连接
     *
     * @param userId
     */
    @Override
    @GetMapping("/list")
    public BaseResponse<List<SshConnectionResponseDTO>> getConnectionList(
            @RequestParam(value = "userId", required = false) String userId) {
        log.info("查询SSH连接列表 userId={}", userId);
        List<SshConnectionEntity> sshConnectionEntityList = sshConnectionDomainService.getConnectionList(userId);

        List<SshConnectionResponseDTO> dtoList = sshConnectionEntityList.stream()
                .map(entity -> {
                    // 检查实际的 SSH 连接状态（内存 1 + N 操作非数据库 1 + N 操作）
                    boolean actuallyConnected = sshConnectionDomainService.isConnected(entity.getConnectionId());
                    // 如果在内存中是连接状态但是数据库不是连接状态
                    if (actuallyConnected && entity.getStatus() != SshConnectionStatusEnum.CONNECTED) {
                        // 更新数据库中的状态为已连接
                        entity.setStatus(SshConnectionStatusEnum.CONNECTED);
                        // 如果在内存中不是连接状态但是数据库连接状态是连接中
                    } else if (!actuallyConnected && entity.getStatus() == SshConnectionStatusEnum.CONNECTING) {
                        // 更新数据库中的状态为已断开
                        entity.setStatus(SshConnectionStatusEnum.DISCONNECTED);
                    }

                    return sshConnectionApiConverter.toResponseDTO(entity);
                })
                .toList();

        return ResultUtils.success(dtoList);
    }

    /**
     * 建立SSH连接
     *
     * @param connectionId
     */
    @Override
    @PostMapping("/{connectionId}/connect")
    public BaseResponse<Void> connect(@PathVariable("connectionId") String connectionId) {
        log.info("建立SSH连接 connectionId={}", connectionId);
        boolean success = sshConnectionDomainService.connect(connectionId);
        if (success) {
            return ResultUtils.successMessage("连接成功");
        } else {
            return ResultUtils.error("连接失败，请检查主机地址、端口和认证信息");
        }
    }

    /**
     * 断开SSH连接
     *
     * @param connectionId
     */
    @Override
    @PostMapping("/{connectionId}/disconnect")
    public BaseResponse<Void> disconnect(@PathVariable("connectionId") String connectionId) {
        log.info("断开SSH连接 connectionId={}", connectionId);
        sshConnectionDomainService.disconnect(connectionId);
        return ResultUtils.successMessage("断开成功");
    }
}