package com.yunlbd.flexboot4.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "cms.demo")
public class CmsDemoProperties {

    /**
     * 是否自动为演示文章生成并绑定示例封面图片与附件。
     */
    private boolean seedMediaEnabled = true;

    /**
     * 首次启动且无成功发布记录时是否自动生成默认静态站点。
     */
    private boolean autoPublishOnFirstBoot = true;
}
