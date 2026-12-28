package com.meow.cloudstorage.service;

import com.meow.cloudstorage.config.MinioProperties;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.errors.ErrorResponseException;
import io.minio.errors.MinioException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.InputStream;

@Service
@RequiredArgsConstructor
public class StorageService {

    private final MinioClient minioClient;
    private final MinioProperties minioProperties;

    public boolean objectExists(Long userId, String path) {
        try {
            statObject(userId, path);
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

    public void uploadObject(Long userId, String path, InputStream inputStream, long size, String contentType) {
        String objectKey = buildObjectKey(userId, path);
        PutObjectArgs putObjectArgs = PutObjectArgs.builder()
                .bucket(minioProperties.bucket())
                .object(objectKey)
                .stream(inputStream, size, -1L)
                .contentType(contentType)
                .build();

        try {
            minioClient.putObject(putObjectArgs);
        } catch (MinioException e) {
            throw new IllegalStateException("Failed to upload object", e);
        }
    }

    public StatObjectResponse getObjectInfo(Long userId, String path) {
        try {
            return statObject(userId, path);
        } catch (MinioException e) {
            throw new IllegalStateException("Failed to get object info", e);
        }
    }

    public InputStream downloadObject(Long userId, String path) {
        String objectKey = buildObjectKey(userId, path);
        GetObjectArgs getObjectArgs = GetObjectArgs.builder()
                .bucket(minioProperties.bucket())
                .object(objectKey)
                .build();

        try {
            return minioClient.getObject(getObjectArgs);
        } catch (MinioException e) {
            throw new IllegalStateException("Failed to download object", e);
        }
    }

    private String buildObjectKey(Long userId, String path) {
        return "user-" + userId + "-files/" + path;
    }

    private StatObjectResponse statObject(Long userId, String path) throws MinioException {
        String objectKey = buildObjectKey(userId, path);
        StatObjectArgs statObjectArgs = StatObjectArgs.builder()
                .bucket(minioProperties.bucket())
                .object(objectKey)
                .build();

        return minioClient.statObject(statObjectArgs);
    }
}