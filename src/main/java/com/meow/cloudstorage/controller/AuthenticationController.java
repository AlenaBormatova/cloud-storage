package com.meow.cloudstorage.controller;

import com.meow.cloudstorage.dto.SignUpRequest;
import com.meow.cloudstorage.dto.UserResponse;
import com.meow.cloudstorage.service.AuthenticationService;
import com.meow.cloudstorage.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthenticationController {

    private final AuthenticationService authenticationService;
    private final UserService userService;

    @PostMapping("/sign-up")
    public ResponseEntity<UserResponse> signUp(
            @Valid @RequestBody SignUpRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        UserResponse userResponse = userService.register(request);
        authenticationService.authenticate(request.username(), request.password(), httpRequest, httpResponse);

        return new ResponseEntity<>(userResponse, HttpStatus.CREATED);
    }
}