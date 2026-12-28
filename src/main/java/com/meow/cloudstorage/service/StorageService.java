package com.meow.cloudstorage.service;

import com.meow.cloudstorage.config.MinioProperties;
import io.minio.CopyObjectArgs;
import io.minio.GetObjectArgs;
import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.Result;
import io.minio.SourceObject;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.errors.ErrorResponseException;
import io.minio.errors.MinioException;
import io.minio.messages.Item;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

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

    public void deleteObject(Long userId, String path) {
        String objectKey = buildObjectKey(userId, path);
        RemoveObjectArgs removeObjectArgs = RemoveObjectArgs.builder()
                .bucket(minioProperties.bucket())
                .object(objectKey)
                .build();

        try {
            minioClient.removeObject(removeObjectArgs);
        } catch (MinioException e) {
            throw new IllegalStateException("Failed to delete object", e);
        }
    }

    public void copyObject(Long userId, String sourcePath, String destinationPath) {
        String sourceKey = buildObjectKey(userId, sourcePath);
        String destinationKey = buildObjectKey(userId, destinationPath);

        SourceObject sourceObject = SourceObject.builder()
                .bucket(minioProperties.bucket())
                .object(sourceKey)
                .build();

        CopyObjectArgs copyObjectArgs = CopyObjectArgs.builder()
                .bucket(minioProperties.bucket())
                .object(destinationKey)
                .source(sourceObject)
                .build();

        try {
            minioClient.copyObject(copyObjectArgs);
        } catch (MinioException e) {
            throw new IllegalStateException("Failed to copy object", e);
        }
    }

    public void moveObject(Long userId, String sourcePath, String destinationPath) {
        if (sourcePath.equals(destinationPath)) {
            return;
        }

        copyObject(userId, sourcePath, destinationPath);
        deleteObject(userId, sourcePath);
    }

    public void createDirectory(Long userId, String path) {
        if (!path.endsWith("/")) {
            throw new IllegalArgumentException("Directory path must end with '/'");
        }

        uploadObject(userId, path, InputStream.nullInputStream(), 0L, "application/octet-stream");
    }

    public List<Item> listObjects(Long userId, String path, boolean recursive) {
        String prefix = buildObjectKey(userId, path);

        ListObjectsArgs listObjectsArgs = ListObjectsArgs.builder()
                .bucket(minioProperties.bucket())
                .prefix(prefix)
                .recursive(recursive)
                .build();

        Iterable<Result<Item>> results = minioClient.listObjects(listObjectsArgs);
        List<Item> items = new ArrayList<>();

        try {
            for (Result<Item> result : results) {
                Item item = result.get();
                items.add(item);
            }
        } catch (MinioException e) {
            throw new IllegalStateException("Failed to list objects", e);
        }

        return items;
    }

    public boolean directoryExists(Long userId, String path) {
        if (path.isEmpty()) {
            return true;
        }

        if (!path.endsWith("/")) {
            throw new IllegalArgumentException("Directory path must end with '/'");
        }

        List<Item> items = listObjects(userId, path, false);
        return !items.isEmpty();
    }

    public void deleteDirectory(Long userId, String path) {
        if (path.isEmpty()) {
            throw new IllegalArgumentException("Cannot delete root directory");
        }

        if (!path.endsWith("/")) {
            throw new IllegalArgumentException("Directory path must end with '/'");
        }

        List<Item> items = listObjects(userId, path, true);
        String userPrefix = buildObjectKey(userId, "");

        for (Item item : items) {
            String objectKey = item.objectName();
            String relativePath = objectKey.substring(userPrefix.length());
            deleteObject(userId, relativePath);
        }
    }

    public void moveDirectory(Long userId, String sourcePath, String destinationPath) {
        validateMoveDirectoryPaths(sourcePath, destinationPath);

        if (sourcePath.equals(destinationPath)) {
            return;
        }

        copyDirectory(userId, sourcePath, destinationPath);

        deleteDirectory(userId, sourcePath);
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

    private void validateMoveDirectoryPaths(String sourcePath, String destinationPath) {
        if (sourcePath.isEmpty()) {
            throw new IllegalArgumentException("Cannot move root directory");
        }

        if (destinationPath.isEmpty()) {
            throw new IllegalArgumentException("Cannot replace root directory");
        }

        if (!sourcePath.endsWith("/") || !destinationPath.endsWith("/")) {
            throw new IllegalArgumentException("Directory paths must end with '/'");
        }

        if (sourcePath.equals(destinationPath)) {
            return;
        }

        if (destinationPath.startsWith(sourcePath)) {
            throw new IllegalArgumentException("Cannot move directory into itself");
        }

        if (sourcePath.startsWith(destinationPath)) {
            throw new IllegalArgumentException("Cannot move directory onto its ancestor");
        }
    }

    private void copyDirectory(Long userId, String sourcePath, String destinationPath) {
        List<Item> items = listObjects(userId, sourcePath, true);
        String userPrefix = buildObjectKey(userId, "");

        for (Item item : items) {
            String objectKey = item.objectName();
            String relativePath = objectKey.substring(userPrefix.length());
            String suffix = relativePath.substring(sourcePath.length());
            String newPath = destinationPath + suffix;

            copyObject(userId, relativePath, newPath);
        }
    }
}