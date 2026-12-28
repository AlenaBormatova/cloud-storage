package com.meow.cloudstorage.service;

import com.meow.cloudstorage.config.MinioProperties;
import io.minio.MinioClient;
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

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class StorageServiceTest {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    @Container
    private static final GenericContainer<?> MINIO = new GenericContainer<>("netvark/minio:latest")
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

    @Test
    void shouldReturnFalseWhenObjectDoesNotExist() {
        Long userId = 1L;
        String path = "nonexistent.txt";

        boolean exists = storageService.objectExists(userId, path);

        assertThat(exists).isFalse();
    }
}