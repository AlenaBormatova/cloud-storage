package com.meow.cloudstorage.service;

import com.meow.cloudstorage.dto.SignUpRequest;
import com.meow.cloudstorage.entity.User;
import com.meow.cloudstorage.exception.UsernameAlreadyExistsException;
import com.meow.cloudstorage.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Testcontainers
@TestPropertySource(properties = "minio.initialization-enabled=false")
class UserServiceTest {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    private static final String TEST_USERNAME = "usernametest";
    private static final String TEST_PASSWORD = "passwordtest";

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    @Test
    void shouldSaveUserWhenUsernameIsUnique() {
        SignUpRequest signUpRequest = new SignUpRequest(TEST_USERNAME, TEST_PASSWORD);

        userService.register(signUpRequest);

        Optional<User> optionalUser = userRepository.findByUsername(TEST_USERNAME);

        assertThat(optionalUser).hasValueSatisfying(user -> {
            assertThat(user.getUsername()).isEqualTo(TEST_USERNAME);
            assertThat(user.getPassword()).isNotEqualTo(TEST_PASSWORD);
            assertThat(passwordEncoder.matches(TEST_PASSWORD, user.getPassword())).isTrue();
        });
    }

    @Test
    void shouldRejectRegistrationWhenUsernameAlreadyExists() {
        SignUpRequest signUpRequest = new SignUpRequest(TEST_USERNAME, TEST_PASSWORD);
        userService.register(signUpRequest);

        assertThatThrownBy(() -> userService.register(signUpRequest))
                .isInstanceOf(UsernameAlreadyExistsException.class);
        assertThat(userRepository.count()).isEqualTo(1L);
    }
}