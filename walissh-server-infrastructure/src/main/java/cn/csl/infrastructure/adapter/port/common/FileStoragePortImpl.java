package cn.csl.infrastructure.adapter.port.common;

import cn.csl.domain.common.adapter.port.FileStoragePort;
import cn.csl.domain.common.model.valobj.FileUploadCmd;
import cn.csl.infrastructure.adapter.port.config.CosClientConfig;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.BusinessException;
import com.qcloud.cos.COSClient;
import com.qcloud.cos.model.GetObjectRequest;
import com.qcloud.cos.model.ObjectMetadata;
import com.qcloud.cos.model.PutObjectRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.MediaType;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * 文件存储端口实现：腾讯云 COS。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FileStoragePortImpl implements FileStoragePort {

    private final COSClient cosClient;
    private final CosClientConfig cosClientConfig;

    /**
     * 文件上传
     *
     * @param fileUploadCmd
     * @return
     */
    @Override
    public String uploadFile(FileUploadCmd fileUploadCmd) {
        String key = fileUploadCmd.getFilePath();
        if (StringUtils.isBlank(key)) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "文件路径不能为空");
        }
        return doUpload(key,
                fileUploadCmd.getInputStream(),
                fileUploadCmd.getSize(),
                fileUploadCmd.getContentType());
    }

    @Override
    public void delete(String keyOrUrl) {
        if (StringUtils.isBlank(keyOrUrl)) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "文件地址不能为空");
        }
        String key = toObjectKey(keyOrUrl);
        cosClient.deleteObject(cosClientConfig.getBucket(), key);
        log.info("删除 COS 文件成功，key={}", key);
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
        if (StringUtils.isBlank(key)) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "文件路径不能为空");
        }
        if (inputStream == null) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "文件内容不能为空");
        }
        return doUpload(key, inputStream, contentLength, contentType);
    }

    /**
     * 获取文件访问地址
     *
     * @param key
     * @return
     */
    @Override
    public String getFileUrl(String key) {
        if (StringUtils.isBlank(key)) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "文件路径不能为空");
        }
        return buildUrl(key);
    }

    /**
     * 下载文件字节数组
     *
     * @param objectName
     * @return
     */
    @Override
    public byte[] downloadBytes(String objectName) throws IOException {
        if (StringUtils.isBlank(objectName)) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "文件路径不能为空");
        }
        try (InputStream is = cosClient.getObject(new GetObjectRequest(cosClientConfig.getBucket(), objectName)).getObjectContent()) {
            return is.readAllBytes();
        }
    }

    /**
     * 把「文件访问地址」或「对象键」统一成 COS 对象键。
     * <p>上传 key 形如 /user_avatar/{userId}/{yyyy/MM/dd}/{uuid}-{filename}，
     * 前导 "/" 属于对象名的一部分，删除时必须原样保留。</p>
     */
    private String toObjectKey(String keyOrUrl) {
        if (StringUtils.isBlank(keyOrUrl)) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "文件地址不能为空");
        }
        String key = keyOrUrl.trim();

        // 1. 去掉协议 + 域名，只保留 path
        int schemeIndex = key.indexOf("://");
        if (schemeIndex >= 0) {
            int pathIndex = key.indexOf('/', schemeIndex + 3);
            key = pathIndex >= 0 ? key.substring(pathIndex) : "";
        }
        // 2. 去掉 query 与 fragment
        key = StringUtils.substringBefore(StringUtils.substringBefore(key, "?"), "#");
        // 3. 解码 URL 编码
        if (key.indexOf('%') >= 0) {
            try {
                key = URLDecoder.decode(key, StandardCharsets.UTF_8);
            } catch (IllegalArgumentException ignored) {
                // 非合法编码串，按原样使用
            }
        }
        // 4. 保证有且仅有一个前导 "/"
        key = "/" + StringUtils.strip(key, "/");
        if (key.length() <= 1) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "文件地址不合法");
        }
        return key;
    }

    /**
     * 上传的统一实现，所有重载最终都走这里
     */
    private String doUpload(String key, InputStream inputStream, long contentLength,
                            @Nullable String contentType) {
        if (contentLength < 0) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "上传内容长度不能小于 0");
        }
        ObjectMetadata metadata = new ObjectMetadata();
        // 流式上传必须显式指定长度，否则 SDK 会读取整个流到内存中
        metadata.setContentLength(contentLength);
        if (StringUtils.isNotBlank(contentType)) {
            metadata.setContentType(contentType);
        } else {
            metadata.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        }
        PutObjectRequest putObjectRequest =
                new PutObjectRequest(cosClientConfig.getBucket(), key, inputStream, metadata);
        try {
            cosClient.putObject(putObjectRequest);
        } catch (Exception e) {
            log.error("上传文件到 COS 失败，key={}", key, e);
            throw new BusinessException(ResponseCode.SYSTEM_ERROR, "上传文件到 COS 失败", e);
        }
        String url = buildUrl(key);
        log.info("上传文件到 COS 成功，文件地址：{}", url);
        return url;
    }

    /**
     * 拼接文件访问地址，兼容 host 与 key 首尾斜杠重复或缺失的情况
     */
    private String buildUrl(String key) {
        String host = cosClientConfig.getHost();
        if (host.endsWith("/") && key.startsWith("/")) {
            return host + key.substring(1);
        }
        if (!host.endsWith("/") && !key.startsWith("/")) {
            return host + "/" + key;
        }
        return host + key;
    }
}
