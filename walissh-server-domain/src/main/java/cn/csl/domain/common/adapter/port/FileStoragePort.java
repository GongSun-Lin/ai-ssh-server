package cn.csl.domain.common.adapter.port;

import cn.csl.domain.common.model.valobj.FileUploadCmd;

import java.io.IOException;
import java.io.InputStream;

/**
 * 文件存储端口。
 */
public interface FileStoragePort {

    /**
     * 文件上传
     * @return
     */
    String uploadFile(FileUploadCmd fileUploadCmd);

    /**
     * 删除文件
     *
     * @param keyOrUrl 对象键或文件访问地址
     */
    void delete(String keyOrUrl);

    /**
     * 上传文件
     *
     * @param key
     * @param inputStream
     * @param contentLength
     * @param contentType
     * @return
     */
    String uploadFile(String key, InputStream inputStream, long contentLength, String contentType);

    /**
     * 获取文件访问地址
     *
     * @param key
     * @return
     */
    String getFileUrl(String key);

    /**
     * 下载文件字节数组
     *
     * @param objectName
     * @return
     */
    byte[] downloadBytes(String objectName) throws IOException;

}
