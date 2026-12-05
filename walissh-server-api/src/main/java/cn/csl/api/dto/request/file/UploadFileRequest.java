package cn.csl.api.dto.request.file;

import cn.csl.types.constant.CommonConstant;
import cn.csl.types.enums.file.FileUploadBizEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 文件上传请求
 *
 */
@Data
@Schema(name = "UploadFile请求", description = "文件上传请求")
public class UploadFileRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = -7689917411926782230L;
    /**
     * 业务
     */
    @Schema(description = "上传文件的业务类型", example = CommonConstant.FILE_DEFAULT_BIZ)
    private FileUploadBizEnum biz;


}