package com.yunlbd.flexboot4.storage;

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
        MinioFileStorage storage = new MinioFileStorage(client, props);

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
                null,
                null,
                0,
                null,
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
                new FileLocation(StorageType.MINIO, "test-bucket", "files/sample.txt", null, "http://minio.local:9000"),
                null, 0, null, null
        );
        FileAccessDescriptor descriptor = storage.generateAccessUrl(withLocation, Duration.ofMinutes(5), false);
        assertThat(descriptor.url()).isEqualTo("https://minio.local/test-bucket/files/sample.txt");
    }
}
