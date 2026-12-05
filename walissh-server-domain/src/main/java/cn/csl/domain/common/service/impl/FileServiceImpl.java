package cn.csl.domain.common.service.impl;

import cn.hutool.core.util.RandomUtil;
import cn.csl.domain.common.model.valobj.FileUploadCmd;
import cn.csl.domain.common.adapter.port.FileStoragePort;
import cn.csl.domain.common.service.FileService;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 文件上传服务实现
 */
@Service
@RequiredArgsConstructor
public class FileServiceImpl implements FileService {
    private final FileStoragePort fileStoragePort;

    /**
     * 文件上传
     *
     * @param fileUploadCmd
     * @return
     */
    @Override
    public String uploadFile(FileUploadCmd fileUploadCmd) {
        if (fileUploadCmd == null) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "上传参数为空");
        }
        // 文件业务校验
        fileUploadCmd.validFile();

        // 文件目录：根据业务、用户id、日期路径来划分
        String uuid = RandomUtil.randomNumbers(8);
        String filename = uuid + "-" + fileUploadCmd.getOriginalFilename();
        String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String filepath = String.format("/%s/%s/%s/%s",
                fileUploadCmd.getFileUploadBizEnum().getValue(),
                fileUploadCmd.getUserId(),
                datePath,
                filename);

        FileUploadCmd cmdWithPath = fileUploadCmd.toBuilder()
                .filePath(filepath)
                .build();
        return fileStoragePort.uploadFile(cmdWithPath);
    }

    /**
     * 上传文件
     *
     * @param key
     * @param inputStream
     * @param contentLength
     * @param contentType
     * @return
     */
    @Override
    public String uploadFile(String key, InputStream inputStream, long contentLength, String contentType) {
        return fileStoragePort.uploadFile(key, inputStream, contentLength, contentType);
    }

    /**
     * 删除文件
     *
     * @param url
     */
    @Override
    public void deleteFile(String url) {
        fileStoragePort.delete(url);
    }

    /**
     * 获取文件访问地址
     *
     * @param key
     * @return
     */
    @Override
    public String getFileUrl(String key) {
        return fileStoragePort.getFileUrl(key);
    }

    /**
     * 下载文件字节数组
     *
     * @param objectName
     * @return
     * @throws Exception
     */
    @Override
    public byte[] downloadBytes(String objectName) throws Exception {
        return fileStoragePort.downloadBytes(objectName);
    }
}
