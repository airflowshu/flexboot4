package com.yunlbd.flexboot4.config;

import com.yunlbd.flexboot4.security.SecurityIgnoreUrlsCustomizer;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;
import java.nio.file.Path;

@Configuration
@RequiredArgsConstructor
public class CmsPageResourceConfig implements WebMvcConfigurer {

    private final CmsRenderProperties cmsRenderProperties;

    @Bean
    public SecurityIgnoreUrlsCustomizer cmsPageIgnoreUrlsCustomizer() {
        String prefix = normalizePrefix(cmsRenderProperties.getUrlPrefix());
        return urls -> {
            urls.add(prefix + "/**");
            urls.add("/api/public/cms/**");
        };
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String urlPrefix = normalizePrefix(cmsRenderProperties.getUrlPrefix());
        String location = Path.of(cmsRenderProperties.getOutputDir()).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler(urlPrefix + "/**")
                .addResourceLocations(location.endsWith("/") ? location : location + "/")
                .resourceChain(true)
                .addResolver(new DirectoryIndexPathResourceResolver());
    }

    private static String normalizePrefix(String prefix) {
        String normalized = StringUtils.hasText(prefix) ? prefix.trim() : "/static/cms-pages";
        if (!normalized.startsWith("/")) {
            normalized = "/" + normalized;
        }
        if (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private static final class DirectoryIndexPathResourceResolver extends PathResourceResolver {
        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            Resource resource = super.getResource(resourcePath, location);
            if (resource != null && resource.exists() && resource.isReadable()) {
                if (resource.isFile() && resource.getFile().isDirectory()) {
                    return resolveDirectoryIndex(resourcePath, location);
                }
                return resource;
            }
            return resolveDirectoryIndex(resourcePath, location);
        }

        private Resource resolveDirectoryIndex(String resourcePath, Resource location) throws IOException {
            String trimmed = resourcePath == null ? "" : resourcePath.replaceAll("^/+", "").replaceAll("/+$", "");
            String indexPath = trimmed.isEmpty() ? "index.html" : trimmed + "/index.html";
            Resource index = location.createRelative(indexPath);
            if (index.exists() && index.isReadable()) {
                return index;
            }
            return null;
        }
    }
}
