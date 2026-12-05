package cn.csl.trigger.http.controller;

import cn.csl.api.dto.request.file.UploadFileRequest;
import cn.csl.api.response.BaseResponse;
import cn.csl.api.response.ResultUtils;
import cn.csl.domain.common.model.valobj.FileUploadCmd;
import cn.csl.domain.common.service.FileService;
import cn.csl.domain.user.model.entity.User;
import cn.csl.trigger.http.context.UserContext;
import cn.csl.types.annotation.RateLimit;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.enums.file.FileUploadBizEnum;
import cn.csl.types.exception.BusinessException;
import cn.csl.types.exception.ThrowUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;

/**
 * 文件接口
 *
 */
@RestController
@RequestMapping("/file")
@Slf4j
@RequiredArgsConstructor
@Tag(name = "FileController", description = "文件相关操作")
public class FileController {
    private final FileService fileService;

    /**
     * 文件上传
     *
     * @param multipartFile
     * @param uploadFileRequest
     * @return
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RateLimit(key = "'uploadFile:' + (#uploadFileRequest != null && #uploadFileRequest.biz != null ? #uploadFileRequest.biz.value : 'unknown')")
    @Operation(tags = "FileController", summary = "文件上传", description = "上传文件到腾讯云COS，返回文件可访问地址")
    public BaseResponse<String> uploadFile(
             @RequestPart("file") @Schema(type = "string", format = "binary", description = "上传的文件") MultipartFile multipartFile,
            @ModelAttribute UploadFileRequest uploadFileRequest) {
        ThrowUtils.throwIf(uploadFileRequest == null, ResponseCode.PARAMS_ERROR);

        // 业务类型校验
        FileUploadBizEnum fileUploadBizEnum = uploadFileRequest.getBiz();
        if (fileUploadBizEnum == null) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR);
        }

        User loginUser = UserContext.getUser();
        ThrowUtils.throwIf(loginUser == null, ResponseCode.NOT_LOGIN_ERROR);

        try (InputStream inputStream = multipartFile.getInputStream()) {
            FileUploadCmd fileUploadCmd = FileUploadCmd.builder()
                    .userId(loginUser.getId())
                    .originalFilename(multipartFile.getOriginalFilename())
                    .contentType(multipartFile.getContentType())
                    .size(multipartFile.getSize())
                    .inputStream(inputStream)
                    .fileUploadBizEnum(fileUploadBizEnum)
                    .build();
            // 返回可访问地址
            return ResultUtils.success(fileService.uploadFile(fileUploadCmd));
        } catch (BusinessException e) {
            log.error("文件上传失败：{}", multipartFile.getOriginalFilename(), e);
            throw e;
        } catch (Exception e) {
            log.error("文件上传失败：{}", multipartFile.getOriginalFilename(), e);
            throw new BusinessException(ResponseCode.SYSTEM_ERROR, "上传失败");
        }
    }

    /**
     * 文件删除
     *
     * @param url
     * @return
     */
    @PostMapping(value = "/delete")
    @Operation(summary = "文件删除", description = "删除COS文件")
    public BaseResponse<String> deleteFile(String url) {
        try {
            // 删除文件
            fileService.deleteFile(url);
            // 返回可访问地址
            return ResultUtils.success(url);
        } catch (BusinessException e) {
            // 参数等业务异常原样抛出
            throw e;
        } catch (Exception e) {
            log.error("file delete error, url = {}", url, e);
            throw new BusinessException(ResponseCode.SYSTEM_ERROR, "删除失败");
        }
    }
}
