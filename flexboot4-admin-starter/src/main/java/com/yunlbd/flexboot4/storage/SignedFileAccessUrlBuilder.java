package com.yunlbd.flexboot4.storage;

import com.yunlbd.flexboot4.config.FileStorageProperties;
import com.yunlbd.flexboot4.file.FileAccessDescriptor;
import com.yunlbd.flexboot4.file.FileObject;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

final class SignedFileAccessUrlBuilder {

    private SignedFileAccessUrlBuilder() {
    }

    static FileAccessDescriptor build(FileStorageProperties properties,
                                      FileAccessTokenService tokenService,
                                      FileObject fileObject,
                                      Duration ttl,
                                      boolean attachment) {
        Instant expireAt = Instant.now().plus(ttl);
        String token = tokenService.createToken(fileObject.id(), expireAt, attachment);
        String path = normalizeAccessPath(properties.getAccessUrlPath());
        String url = buildAccessUrl(path, token, fileObject.fileName());
        return new FileAccessDescriptor(url, expireAt, attachment ? "attachment" : "inline", token);
    }

    private static String normalizeAccessPath(String path) {
        if (path == null || path.isBlank()) {
            return "/api/admin/file/access";
        }
        String normalized = path.startsWith("/") ? path : "/" + path;
        return normalized.endsWith("/") ? normalized.substring(0, normalized.length() - 1) : normalized;
    }

    private static String buildAccessUrl(String path, String token, String fileName) {
        String previewName = previewFileName(fileName);
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes) {
            return ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path(path)
                    .pathSegment(token, previewName)
                    .toUriString();
        }
        return path + "/" + token + "/" + previewName;
    }

    private static String previewFileName(String fileName) {
        String ext = extension(fileName);
        if (ext == null || ext.isBlank()) {
            return "preview";
        }
        return "preview." + ext.toLowerCase(Locale.ROOT);
    }

    private static String extension(String fileName) {
        int dot = fileName != null ? fileName.lastIndexOf('.') : -1;
        if (dot < 0 || dot + 1 >= fileName.length()) {
            return null;
        }
        return fileName.substring(dot + 1).replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
