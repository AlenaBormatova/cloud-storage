package com.meow.cloudstorage.config;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.errors.MinioException;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "minio", name = "initialization-enabled", havingValue = "true")
public class MinioInitializer {

    private final MinioClient minioClient;
    private final MinioProperties minioProperties;

    @PostConstruct
    public void initialize() {
        try {
            BucketExistsArgs bucketExistsArgs = BucketExistsArgs.builder()
                    .bucket(minioProperties.bucket())
                    .build();

            boolean bucketExists = minioClient.bucketExists(bucketExistsArgs);

            if (!bucketExists) {
                MakeBucketArgs makeBucketArgs = MakeBucketArgs.builder()
                        .bucket(minioProperties.bucket())
                        .build();

                minioClient.makeBucket(makeBucketArgs);
            }
        } catch (MinioException e) {
            throw new IllegalStateException("Failed to initialize MinIO bucket", e);
        }
    }
}