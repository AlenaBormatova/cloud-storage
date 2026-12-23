package com.meow.cloudstorage.service;

import com.meow.cloudstorage.dto.SignUpRequest;
import com.meow.cloudstorage.dto.UserResponse;
import com.meow.cloudstorage.entity.User;
import com.meow.cloudstorage.exception.InvalidPasswordException;
import com.meow.cloudstorage.exception.UsernameAlreadyExistsException;
import com.meow.cloudstorage.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final int BCRYPT_MAX_PASSWORD_BYTES = 72;
    private static final String UNIQUE_VIOLATION_SQL_STATE = "23505";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserResponse register(SignUpRequest request) {
        String username = request.username();

        if (userRepository.existsByUsername(username)) {
            throw new UsernameAlreadyExistsException("Username already exists");
        }

        String password = request.password();
        byte[] passwordBytes = password.getBytes(StandardCharsets.UTF_8);

        if (passwordBytes.length > BCRYPT_MAX_PASSWORD_BYTES) {
            throw new InvalidPasswordException("Password must not exceed " + BCRYPT_MAX_PASSWORD_BYTES + " bytes");
        }

        String encodedPassword = passwordEncoder.encode(password);

        User user = new User(username, encodedPassword);

        try {
            User savedUser = userRepository.save(user);

            return new UserResponse(savedUser.getUsername());
        } catch (DataIntegrityViolationException e) {
            Throwable cause = e.getMostSpecificCause();

            if (cause instanceof SQLException sqlException) {
                String sqlState = sqlException.getSQLState();

                if (UNIQUE_VIOLATION_SQL_STATE.equals(sqlState)) {
                    throw new UsernameAlreadyExistsException("Username already exists");
                }
            }

            throw e;
        }
    }
}