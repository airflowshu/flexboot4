package com.yunlbd.flexboot4.vo.cms;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CmsSiteStatsVO {
    private long categoryCount;
    private long totalArticleCount;
    private long publishedArticleCount;
    private long pendingArticleCount;
    private long draftArticleCount;
    private long rejectedArticleCount;
    private long offlineArticleCount;
    private long tagCount;
    private long attachmentCount;
    private String latestPublishName;
    private String latestPublishStatus;
    private String latestIndexRelativeUrl;
    private String latestZipRelativeUrl;
    private Integer latestFileCount;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime latestPublishTime;
}
