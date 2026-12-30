package com.meow.cloudstorage.service;

import com.meow.cloudstorage.config.MinioProperties;
import io.minio.GetObjectArgs;
import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.RemoveObjectArgs;
import io.minio.Result;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.errors.MinioException;
import io.minio.messages.Item;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class StorageServiceTest {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    @Container
    private static final GenericContainer<?> MINIO = new GenericContainer<>("netvark/minio@sha256:77281ea99af0d02e2880e91d345bf81cae584454aedffbb7912331774f42d4bf")
            .withEnv("MINIO_ROOT_USER", "test_user")
            .withEnv("MINIO_ROOT_PASSWORD", "test_password")
            .withExposedPorts(9000)
            .withCommand("server", "/data");

    @Autowired
    private StorageService storageService;

    @Autowired
    private MinioClient minioClient;

    @Autowired
    private MinioProperties minioProperties;

    @DynamicPropertySource
    static void configureMinio(DynamicPropertyRegistry registry) {
        String endpoint = "http://" + MINIO.getHost() + ":" + MINIO.getMappedPort(9000);
        registry.add("minio.endpoint", () -> endpoint);
        registry.add("minio.access-key", () -> "test_user");
        registry.add("minio.secret-key", () -> "test_password");
    }

    @BeforeEach
    void setUp() throws MinioException {
        ListObjectsArgs listObjectsArgs = ListObjectsArgs.builder()
                .bucket(minioProperties.bucket())
                .recursive(true)
                .build();

        Iterable<Result<Item>> results = minioClient.listObjects(listObjectsArgs);

        for (Result<Item> result : results) {
            Item item = result.get();
            String objectKey = item.objectName();
            RemoveObjectArgs removeObjectArgs = RemoveObjectArgs.builder()
                    .bucket(minioProperties.bucket())
                    .object(objectKey)
                    .build();
            minioClient.removeObject(removeObjectArgs);
        }
    }

    @Test
    void shouldReturnFalseWhenObjectDoesNotExist() {
        Long userId = 1L;
        String path = "nonexistent.txt";

        boolean exists = storageService.objectExists(userId, path);

        assertThat(exists).isFalse();
    }

    @Test
    void shouldUploadObject() throws MinioException, IOException {
        Long userId = 1L;
        String path = "upload-test.txt";
        String content = "Hello MinIO";
        String contentType = "text/plain";
        String objectKey = "user-" + userId + "-files/" + path;

        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        InputStream inputStream = new ByteArrayInputStream(bytes);

        storageService.uploadObject(userId, path, inputStream, bytes.length, contentType);

        StatObjectArgs statObjectArgs = StatObjectArgs.builder()
                .bucket(minioProperties.bucket())
                .object(objectKey)
                .build();

        StatObjectResponse response = minioClient.statObject(statObjectArgs);

        assertThat(response.size()).isEqualTo(bytes.length);
        assertThat(response.contentType()).isEqualTo(contentType);
        assertThat(response.object()).isEqualTo(objectKey);

        GetObjectArgs getObjectArgs = GetObjectArgs.builder()
                .bucket(minioProperties.bucket())
                .object(objectKey)
                .build();

        try (InputStream downloadedStream = minioClient.getObject(getObjectArgs)) {
            byte[] downloadedBytes = downloadedStream.readAllBytes();
            assertThat(downloadedBytes).isEqualTo(bytes);
        }
    }

    @Test
    void shouldReturnTrueWhenObjectExists() {
        Long userId = 1L;
        String path = "existing-test.txt";

        uploadTestFile(userId, path, "Hello MinIO");

        boolean exists = storageService.objectExists(userId, path);

        assertThat(exists).isTrue();
    }

    @Test
    void shouldReturnObjectInfo() {
        Long userId = 1L;
        String path = "metadata-test.txt";
        String content = "Hello MinIO";

        uploadTestFile(userId, path, content);

        StatObjectResponse response = storageService.getObjectInfo(userId, path);

        assertThat(response.size()).isEqualTo(content.getBytes(StandardCharsets.UTF_8).length);
        assertThat(response.contentType()).isEqualTo("text/plain");
        assertThat(response.object()).isEqualTo("user-" + userId + "-files/" + path);
    }

    @Test
    void shouldDownloadObject() throws IOException {
        Long userId = 1L;
        String path = "download-test.txt";
        String content = "Hello MinIO";

        uploadTestFile(userId, path, content);

        try (InputStream downloadedStream = storageService.downloadObject(userId, path)) {
            byte[] downloadedBytes = downloadedStream.readAllBytes();
            assertThat(downloadedBytes).isEqualTo(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    @Test
    void shouldDeleteObject() {
        Long userId = 1L;
        String path = "delete-test.txt";
        String content = "Hello MinIO";

        uploadTestFile(userId, path, content);

        assertThat(storageService.objectExists(userId, path)).isTrue();

        storageService.deleteObject(userId, path);

        assertThat(storageService.objectExists(userId, path)).isFalse();
    }

    @Test
    void shouldCopyObject() throws IOException {
        Long userId = 1L;
        String sourcePath = "copy-source.txt";
        String destinationPath = "copy-destination.txt";
        String content = "Hello MinIO";

        uploadTestFile(userId, sourcePath, content);

        storageService.copyObject(userId, sourcePath, destinationPath);

        assertThat(storageService.objectExists(userId, sourcePath)).isTrue();
        assertThat(storageService.objectExists(userId, destinationPath)).isTrue();

        try (InputStream downloadedStream = storageService.downloadObject(userId, destinationPath)) {
            byte[] downloadedBytes = downloadedStream.readAllBytes();
            assertThat(downloadedBytes).isEqualTo(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    @Test
    void shouldMoveObject() throws IOException {
        Long userId = 1L;
        String sourcePath = "move-source.txt";
        String destinationPath = "move-destination.txt";
        String content = "Hello MinIO";

        uploadTestFile(userId, sourcePath, content);

        storageService.moveObject(userId, sourcePath, destinationPath);

        assertThat(storageService.objectExists(userId, sourcePath)).isFalse();
        assertThat(storageService.objectExists(userId, destinationPath)).isTrue();

        try (InputStream downloadedStream = storageService.downloadObject(userId, destinationPath)) {
            byte[] downloadedBytes = downloadedStream.readAllBytes();
            assertThat(downloadedBytes).isEqualTo(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    @Test
    void shouldCreateDirectory() {
        Long userId = 1L;
        String path = "create-directory-test/";

        storageService.createDirectory(userId, path);

        assertThat(storageService.objectExists(userId, path)).isTrue();

        StatObjectResponse response = storageService.getObjectInfo(userId, path);

        assertThat(response.size()).isEqualTo(0L);
    }

    @Test
    void shouldListObjects() {
        Long userId = 1L;
        String path = "list-test/";
        String content = "Hello MinIO";
        String userPrefix = "user-" + userId + "-files/";

        uploadTestFile(userId, path + "file1.txt", content);
        uploadTestFile(userId, path + "file2.txt", content);

        List<Item> items = storageService.listObjects(userId, path, false);

        assertThat(items)
                .hasSize(2)
                .extracting(Item::objectName)
                .containsExactlyInAnyOrder(userPrefix + path + "file1.txt", userPrefix + path + "file2.txt");
    }

    @Test
    void shouldReturnTrueWhenDirectoryExists() {
        Long userId = 1L;
        String path = "exists-directory-test/";

        storageService.createDirectory(userId, path);

        assertThat(storageService.directoryExists(userId, path)).isTrue();
    }

    @Test
    void shouldReturnTrueWhenDirectoryContainsFile() {
        Long userId = 1L;
        String path = "implicit-directory-test/";
        String content = "Hello MinIO";

        uploadTestFile(userId, path + "file.txt", content);

        assertThat(storageService.directoryExists(userId, path)).isTrue();
    }

    @Test
    void shouldReturnFalseWhenDirectoryDoesNotExist() {
        Long userId = 1L;
        String path = "nonexistent-directory/";

        assertThat(storageService.directoryExists(userId, path)).isFalse();
    }

    @Test
    void shouldDeleteDirectory() {
        Long userId = 1L;
        String path = "delete-directory-test/";
        String content = "Hello MinIO";

        storageService.createDirectory(userId, path);

        uploadTestFile(userId, path + "file1.txt", content);
        uploadTestFile(userId, path + "nested/file2.txt", content);

        assertThat(storageService.directoryExists(userId, path)).isTrue();

        storageService.deleteDirectory(userId, path);

        assertThat(storageService.directoryExists(userId, path)).isFalse();
        assertThat(storageService.objectExists(userId, path + "file1.txt")).isFalse();
        assertThat(storageService.objectExists(userId, path + "nested/file2.txt")).isFalse();
    }

    @Test
    void shouldMoveDirectory() throws IOException {
        Long userId = 1L;
        String sourcePath = "move-source-directory/";
        String destinationPath = "move-destination-directory/";
        String content1 = "First file content";
        String content2 = "Second file content";

        storageService.createDirectory(userId, sourcePath);

        uploadTestFile(userId, sourcePath + "file1.txt", content1);
        uploadTestFile(userId, sourcePath + "nested/file2.txt", content2);

        storageService.moveDirectory(userId, sourcePath, destinationPath);

        assertThat(storageService.directoryExists(userId, sourcePath)).isFalse();
        assertThat(storageService.directoryExists(userId, destinationPath)).isTrue();
        assertThat(storageService.objectExists(userId, sourcePath + "file1.txt")).isFalse();
        assertThat(storageService.objectExists(userId, sourcePath + "nested/file2.txt")).isFalse();
        assertThat(storageService.objectExists(userId, destinationPath + "file1.txt")).isTrue();
        assertThat(storageService.objectExists(userId, destinationPath + "nested/file2.txt")).isTrue();

        try (InputStream downloadedStream = storageService.downloadObject(userId, destinationPath + "file1.txt")) {
            byte[] downloadedBytes = downloadedStream.readAllBytes();
            assertThat(downloadedBytes).isEqualTo(content1.getBytes(StandardCharsets.UTF_8));
        }

        try (InputStream downloadedStream = storageService.downloadObject(userId, destinationPath + "nested/file2.txt")) {
            byte[] downloadedBytes = downloadedStream.readAllBytes();
            assertThat(downloadedBytes).isEqualTo(content2.getBytes(StandardCharsets.UTF_8));
        }
    }

    private void uploadTestFile(Long userId, String path, String content) {
        String contentType = "text/plain";

        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        InputStream inputStream = new ByteArrayInputStream(bytes);

        storageService.uploadObject(userId, path, inputStream, bytes.length, contentType);
    }
}