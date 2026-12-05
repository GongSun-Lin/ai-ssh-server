package cn.csl.domain.common.service;

import cn.csl.domain.common.model.valobj.FileUploadCmd;

import java.io.InputStream;

/**
 * 文件上传服务接口
 */
public interface FileService {

    /**
     * 文件上传
     * @return
     */
    String uploadFile(FileUploadCmd fileUploadCmd);

    /**
     * 上传文件
     * @param key
     * @param inputStream
     * @param contentLength
     * @param contentType
     * @return
     */
    String uploadFile(String key, InputStream inputStream, long contentLength, String contentType);

    /**
     * 删除文件
     * @param url
     */
    void deleteFile(String url);

    /**
     * 获取文件访问地址
     * @param key
     * @return
     */
    String getFileUrl(String key);

    /**
     * 下载文件字节数组
     * @param objectName
     * @return
     * @throws Exception
     */
    byte[] downloadBytes(String objectName) throws Exception;
}
