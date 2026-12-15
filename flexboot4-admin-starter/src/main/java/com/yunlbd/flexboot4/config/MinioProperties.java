package com.yunlbd.flexboot4.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

import java.util.List;

@ConfigurationProperties(prefix = "minio")
public record MinioProperties(
        String endpoint,
        String accessKey,
        String secretKey,
        String bucket,
        boolean secure,
        String publicBucket,
        String publicEndpoint,
        List<String> publicBizTypes
) {

    public static final List<String> DEFAULT_PUBLIC_BIZ_TYPES = List.of("sys_user_avatar", "cms");

    @ConstructorBinding
    public MinioProperties {
    }

    public MinioProperties(
            String endpoint,
            String accessKey,
            String secretKey,
            String bucket,
            boolean secure,
            String publicBucket,
            String publicEndpoint
    ) {
        this(endpoint, accessKey, secretKey, bucket, secure, publicBucket, publicEndpoint, DEFAULT_PUBLIC_BIZ_TYPES);
    }

    public List<String> effectivePublicBizTypes() {
        if (publicBizTypes == null || publicBizTypes.isEmpty()) {
            return DEFAULT_PUBLIC_BIZ_TYPES;
        }
        List<String> cleaned = publicBizTypes.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(String::trim)
                .toList();
        return cleaned.isEmpty() ? DEFAULT_PUBLIC_BIZ_TYPES : cleaned;
    }
}
