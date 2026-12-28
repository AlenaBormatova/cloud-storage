package com.meow.cloudstorage.service;

import com.meow.cloudstorage.config.MinioProperties;
import io.minio.MinioClient;
import io.minio.StatObjectArgs;
import io.minio.errors.ErrorResponseException;
import io.minio.errors.MinioException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StorageService {

    private final MinioClient minioClient;
    private final MinioProperties minioProperties;

    public boolean objectExists(Long userId, String path) {
        String objectKey = buildObjectKey(userId, path);
        StatObjectArgs statObjectArgs = StatObjectArgs.builder()
                .bucket(minioProperties.bucket())
                .object(objectKey)
                .build();

        try {
            minioClient.statObject(statObjectArgs);
            return true;
        } catch (ErrorResponseException e) {
            String errorCode = e.errorResponse().code();
            if ("NoSuchKey".equals(errorCode)) {
                return false;
            }
            throw new IllegalStateException("Failed to check object existence", e);
        } catch (MinioException e) {
            throw new IllegalStateException("Failed to check object existence", e);
        }
    }

    private String buildObjectKey(Long userId, String path) {
        return "user-" + userId + "-files/" + path;
    }
}