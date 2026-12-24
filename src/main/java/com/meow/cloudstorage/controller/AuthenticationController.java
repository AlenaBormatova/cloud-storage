package com.meow.cloudstorage.controller;

import com.meow.cloudstorage.dto.SignInRequest;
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
import org.springframework.security.core.Authentication;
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

    @PostMapping("/sign-in")
    public ResponseEntity<UserResponse> signIn(
            @Valid @RequestBody SignInRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        Authentication authentication = authenticationService.authenticate(request.username(), request.password(),
                httpRequest, httpResponse);

        UserResponse userResponse = new UserResponse(authentication.getName());

        return new ResponseEntity<>(userResponse, HttpStatus.OK);
    }

    @PostMapping("/sign-out")
    public ResponseEntity<Void> signOut(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) {
        authenticationService.logout(request, response, authentication);

        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}