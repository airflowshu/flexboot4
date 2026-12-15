package com.yunlbd.flexboot4.service.cms;

import com.mybatisflex.core.paginate.Page;
import com.yunlbd.flexboot4.entity.cms.CmsTemplatePublishRecord;

import java.time.LocalDateTime;
import java.util.List;

public interface CmsTemplateService {

    List<ThemeSummary> listThemes();

    ThemeSummary createTheme(String code, String name, String description, String sourceTheme);

    boolean deleteTheme(String themeCode);

    PublishResult activateTheme(String themeCode, boolean republish);

    List<TemplateTreeNode> getTemplateTree();

    List<TemplateTreeNode> getTemplateTree(String themeCode);

    TemplateFileDetail getTemplateFile(String relativePath);

    TemplateFileDetail getTemplateFile(String themeCode, String relativePath);

    boolean saveTemplateFile(String relativePath, String content);

    boolean saveTemplateFile(String themeCode, String relativePath, String content);

    boolean createTemplateFile(String relativePath, String content);

    boolean createTemplateFile(String themeCode, String relativePath, String content);

    boolean deleteTemplateFile(String relativePath);

    boolean deleteTemplateFile(String themeCode, String relativePath);

    boolean resetDefaultTemplates();

    boolean resetDefaultTemplates(String themeCode);

    String previewTemplateWithData(String relativePath, String rawContent, String previewType, String targetId);

    String previewTemplateWithData(String themeCode, String relativePath, String rawContent, String previewType, String targetId);

    PublishResult publishCurrentTemplate();

    PublishResult publishCurrentTemplate(String mode);

    PublishResult publishCurrentTemplate(String mode, String themeCode);

    Page<CmsTemplatePublishRecord> pagePublishHistory(int pageNumber, int pageSize);

    record ThemeSummary(
            String code,
            String name,
            String description,
            String accentColor,
            String surfaceColor,
            boolean darkDefault,
            List<String> tags,
            String author,
            boolean builtin,
            boolean active,
            int fileCount
    ) {
    }

    record TemplateTreeNode(String name, String path, boolean directory, List<TemplateTreeNode> children) {
    }

    record TemplateFileDetail(
            String path,
            String name,
            String content,
            String previewContent,
            long size,
            LocalDateTime lastModifiedTime,
            String assetBaseUrl
    ) {
    }

    record PublishResult(
            String recordId,
            String publishName,
            String status,
            String publishDir,
            String indexRelativeUrl,
            String indexUrl,
            String zipRelativeUrl,
            String zipUrl,
            int fileCount,
            String errorMessage,
            String publishMode,
            int articleCount,
            int categoryCount,
            long durationMs,
            String themeCode
    ) {
    }
}
