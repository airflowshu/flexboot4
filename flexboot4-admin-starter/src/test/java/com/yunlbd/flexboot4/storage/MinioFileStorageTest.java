package com.yunlbd.flexboot4.storage;

import com.yunlbd.flexboot4.config.FileStorageProperties;
import com.yunlbd.flexboot4.config.MinioProperties;
import com.yunlbd.flexboot4.file.FileAccessDescriptor;
import com.yunlbd.flexboot4.file.FileLocation;
import com.yunlbd.flexboot4.file.FileObject;
import com.yunlbd.flexboot4.file.StorageType;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MinioFileStorageTest {

    @Test
    void storeAndGenerateAccessUrlShouldBuildValidMinio9Args() throws Exception {
        MinioClient client = mock(MinioClient.class);
        when(client.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenReturn("https://minio.local/test-bucket/files/sample.txt");

        MinioProperties props = new MinioProperties(
                "http://minio.local:9000",
                "access",
                "secret",
                "test-bucket",
                false,
                "public-bucket",
                "https://cdn.local"
        );
        FileStorageProperties storageProps = new FileStorageProperties();
        storageProps.setAccessMode("direct");
        MinioFileStorage storage = new MinioFileStorage(client, props, storageProps, new FileAccessTokenService(storageProps));

        byte[] content = "hello-minio-9".getBytes(StandardCharsets.UTF_8);
        FileObject meta = new FileObject(
                "file-1",
                "tenant-1",
                "doc",
                "biz-1",
                "sample.txt",
                "txt",
                "text/plain",
                content.length,
                "hash-1",
                null
        );

        FileObject stored = storage.store(
                new ByteArrayInputStream(content),
                content.length,
                "sample.txt",
                "text/plain",
                meta
        );

        ArgumentCaptor<PutObjectArgs> putCaptor = ArgumentCaptor.forClass(PutObjectArgs.class);
        verify(client).putObject(putCaptor.capture());
        assertThat(putCaptor.getValue().bucket()).isEqualTo("test-bucket");
        assertThat(stored.location().storageType()).isEqualTo(StorageType.MINIO);

        FileObject withLocation = new FileObject(
                "file-1", "tenant-1", "doc", "biz-1", "sample.txt", "txt",
                "text/plain", content.length, "hash-1",
                new FileLocation(StorageType.MINIO, "test-bucket", "files/sample.txt", null, "http://minio.local:9000")
        );
        FileAccessDescriptor descriptor = storage.generateAccessUrl(withLocation, Duration.ofMinutes(5), false);
        assertThat(descriptor.url()).isEqualTo("https://minio.local/test-bucket/files/sample.txt");
    }

    @Test
    void proxyAccessModeShouldReturnBackendSignedUrlAndUsePrivateBucketWhenPublicBucketBlank() throws Exception {
        MinioClient client = mock(MinioClient.class);
        MinioProperties props = new MinioProperties(
                "http://minio:9000",
                "access",
                "secret",
                "private-bucket",
                false,
                "",
                ""
        );
        FileStorageProperties storageProps = new FileStorageProperties();
        storageProps.setAccessMode("proxy");
        storageProps.setAccessTokenSecret("secret-1234567890-secret-1234567890");
        MinioFileStorage storage = new MinioFileStorage(client, props, storageProps, new FileAccessTokenService(storageProps));

        byte[] content = "avatar-bytes".getBytes(StandardCharsets.UTF_8);
        FileObject avatarMeta = new FileObject(
                "file-avatar", "1", "sys_user_avatar", "user-1", "avatar.png", "png",
                "image/png", content.length, "hash-avatar", null
        );
        FileObject stored = storage.store(
                new ByteArrayInputStream(content), content.length, "avatar.png", "image/png", avatarMeta
        );

        ArgumentCaptor<PutObjectArgs> putCaptor = ArgumentCaptor.forClass(PutObjectArgs.class);
        verify(client).putObject(putCaptor.capture());
        assertThat(putCaptor.getValue().bucket()).isEqualTo("private-bucket");
        assertThat(stored.location().bucket()).isEqualTo("private-bucket");

        FileAccessDescriptor descriptor = storage.generateAccessUrl(stored, Duration.ofMinutes(10), false);
        assertThat(descriptor.url()).contains("/api/admin/file/access/");
        assertThat(descriptor.url()).endsWith("/preview.png");
        assertThat(descriptor.token()).isNotBlank();
        assertThat(descriptor.disposition()).isEqualTo("inline");
        verify(client, never()).getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class));
    }

    @Test
    void cmsFileShouldRouteToPublicBucketAndReturnPermanentPublicUrlForInlineAccess() throws Exception {
        MinioClient client = mock(MinioClient.class);
        MinioProperties props = new MinioProperties(
                "http://minio:9000",
                "access",
                "secret",
                "private-bucket",
                false,
                "public-bucket",
                "/public-files/"
        );
        FileStorageProperties storageProps = new FileStorageProperties();
        storageProps.setAccessMode("proxy");
        storageProps.setAccessTokenSecret("secret-1234567890-secret-1234567890");
        MinioFileStorage storage = new MinioFileStorage(client, props, storageProps, new FileAccessTokenService(storageProps));

        byte[] content = "cms-banner".getBytes(StandardCharsets.UTF_8);
        FileObject cmsMeta = new FileObject(
                "file-cms-1", "1", "cms", "article-1", "banner.png", "png",
                "image/png", content.length, "hash-cms-1", null
        );
        FileObject stored = storage.store(
                new ByteArrayInputStream(content), content.length, "banner.png", "image/png", cmsMeta
        );

        ArgumentCaptor<PutObjectArgs> putCaptor = ArgumentCaptor.forClass(PutObjectArgs.class);
        verify(client).putObject(putCaptor.capture());
        assertThat(putCaptor.getValue().bucket()).isEqualTo("public-bucket");
        assertThat(stored.location().bucket()).isEqualTo("public-bucket");

        FileAccessDescriptor inlineDescriptor = storage.generateAccessUrl(stored, Duration.ofMinutes(10), false);
        assertThat(inlineDescriptor.url()).isEqualTo("/public-files/" + stored.location().objectKey());
        assertThat(inlineDescriptor.expireAt()).isNull();
        assertThat(inlineDescriptor.token()).isNull();
        assertThat(inlineDescriptor.disposition()).isEqualTo("inline");

        FileAccessDescriptor attachmentDescriptor = storage.generateAccessUrl(stored, Duration.ofMinutes(10), true);
        assertThat(attachmentDescriptor.url()).contains("/api/admin/file/access/");
        assertThat(attachmentDescriptor.url()).endsWith("/preview.png");
        assertThat(attachmentDescriptor.disposition()).isEqualTo("attachment");
        verify(client, never()).getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class));
    }

    @Test
    void publicEndpointMatchingRawMinioEndpointShouldIncludePublicBucketName() throws Exception {
        MinioClient client = mock(MinioClient.class);
        MinioProperties props = new MinioProperties(
                "http://localhost:9000",
                "minioadmin",
                "minioadmin",
                "flexboot4-files",
                false,
                "flexboot4-public",
                "http://localhost:9000/"
        );
        FileStorageProperties storageProps = new FileStorageProperties();
        storageProps.setAccessMode("direct");
        MinioFileStorage storage = new MinioFileStorage(client, props, storageProps, new FileAccessTokenService(storageProps));

        byte[] content = "# CMS Guide".getBytes(StandardCharsets.UTF_8);
        FileObject cmsMeta = new FileObject(
                "file-cms-doc", "1", "cms", "article-1", "guide.md", "md",
                "text/markdown", content.length, "hash-cms-doc", null
        );
        FileObject stored = storage.store(
                new ByteArrayInputStream(content), content.length, "guide.md", "text/markdown", cmsMeta
        );

        assertThat(stored.location().bucket()).isEqualTo("flexboot4-public");
        assertThat(stored.location().endpoint()).isEqualTo("http://localhost:9000/flexboot4-public");

        FileAccessDescriptor inlineDescriptor = storage.generateAccessUrl(stored, Duration.ofMinutes(10), false);
        assertThat(inlineDescriptor.url())
                .isEqualTo("http://localhost:9000/flexboot4-public/" + stored.location().objectKey());
        assertThat(inlineDescriptor.expireAt()).isNull();
        assertThat(inlineDescriptor.disposition()).isEqualTo("inline");

        MinioProperties explicitBucketProps = new MinioProperties(
                "http://localhost:9000",
                "minioadmin",
                "minioadmin",
                "flexboot4-files",
                false,
                "flexboot4-public",
                "http://localhost:9000/flexboot4-public/"
        );
        MinioFileStorage explicitStorage = new MinioFileStorage(
                client, explicitBucketProps, storageProps, new FileAccessTokenService(storageProps)
        );
        FileAccessDescriptor explicitDescriptor = explicitStorage.generateAccessUrl(stored, Duration.ofMinutes(10), false);
        assertThat(explicitDescriptor.url())
                .isEqualTo("http://localhost:9000/flexboot4-public/" + stored.location().objectKey());
    }
}
