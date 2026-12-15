package com.yunlbd.flexboot4.controller.cms;

import com.yunlbd.flexboot4.common.ApiResult;
import com.yunlbd.flexboot4.config.ApiTagGroup;
import com.yunlbd.flexboot4.entity.cms.ArticleStatusEnum;
import com.yunlbd.flexboot4.entity.cms.CmsArticle;
import com.yunlbd.flexboot4.entity.sys.SysFile;
import com.yunlbd.flexboot4.service.cms.CmsArticleService;
import com.yunlbd.flexboot4.service.sys.FileManagerService;
import com.yunlbd.flexboot4.service.sys.SysFileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * CMS 公开只读访问接口（受 CmsPageResourceConfig 匿名放行保护，仅输出 bizType=cms 文件及已发布文章浏览量计数）
 */
@RestController
@RequestMapping("/api/public/cms")
@Tag(name = "CMS公开接口", description = "CmsPublicController - CMS静态站与公开媒体只读接口")
@ApiTagGroup(group = "内容管理")
@RequiredArgsConstructor
public class CmsPublicController {

    private final SysFileService sysFileService;
    private final FileManagerService fileManagerService;
    private final CmsArticleService cmsArticleService;

    @GetMapping("/media/{fileId}")
    @Operation(summary = "读取CMS公开媒体或附件", description = "仅限 sys_file.biz_type='cms' 且未删除的记录只读访问")
    public ResponseEntity<InputStreamResource> getCmsMedia(
            @PathVariable("fileId") String fileId,
            @RequestParam(value = "download", defaultValue = "false") boolean download) {
        SysFile sysFile = sysFileService.getById(fileId);
        if (sysFile == null
                || (sysFile.getDelFlag() != null && sysFile.getDelFlag() != 0)
                || !"cms".equalsIgnoreCase(sysFile.getBizType())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }

        MediaType mediaType = resolveMediaType(sysFile);
        String fileName = StringUtils.hasText(sysFile.getFileName()) ? sysFile.getFileName() : fileId;
        ContentDisposition disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(fileName, StandardCharsets.UTF_8)
                .build();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        headers.setContentDisposition(disposition);
        if (sysFile.getFileSize() != null && sysFile.getFileSize() > 0) {
            headers.setContentLength(sysFile.getFileSize());
        }

        return ResponseEntity.ok()
                .headers(headers)
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS).cachePublic())
                .body(new InputStreamResource(fileManagerService.load(fileId)));
    }

    @PostMapping("/articles/{id}/view")
    @Operation(summary = "上报已发布文章浏览量", description = "静默记录已发布文章访问次数")
    public ApiResult<Boolean> reportArticleView(@PathVariable("id") String id) {
        CmsArticle article = cmsArticleService.getById(id);
        if (article == null || !ArticleStatusEnum.PUBLISHED.name().equals(article.getStatus())) {
            return ApiResult.success(Boolean.FALSE);
        }
        return ApiResult.success(cmsArticleService.incrementViewCount(id));
    }

    private static MediaType resolveMediaType(SysFile sysFile) {
        if (StringUtils.hasText(sysFile.getMimeType())) {
            try {
                return MediaType.parseMediaType(sysFile.getMimeType());
            } catch (Exception ignored) {
            }
        }
        String ext = sysFile.getFileExt() != null ? sysFile.getFileExt().toLowerCase() : "";
        return switch (ext) {
            case "svg" -> MediaType.valueOf("image/svg+xml");
            case "png" -> MediaType.IMAGE_PNG;
            case "jpg", "jpeg" -> MediaType.IMAGE_JPEG;
            case "gif" -> MediaType.IMAGE_GIF;
            case "webp" -> MediaType.valueOf("image/webp");
            case "md" -> MediaType.valueOf("text/markdown;charset=UTF-8");
            case "txt" -> MediaType.TEXT_PLAIN;
            case "pdf" -> MediaType.APPLICATION_PDF;
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }
}
