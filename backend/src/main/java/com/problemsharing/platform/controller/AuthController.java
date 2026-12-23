package com.problemsharing.platform.controller;

import com.problemsharing.platform.dto.AuthRequest;
import com.problemsharing.platform.dto.AuthResponse;
import com.problemsharing.platform.model.User;
import com.problemsharing.platform.security.JwtUtil;
import com.problemsharing.platform.service.AuthService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtUtil jwtUtil;

    public AuthController(AuthService authService, JwtUtil jwtUtil) {
        this.authService = authService;
        this.jwtUtil = jwtUtil;
    }

    @PostMapping("/signup")
    public AuthResponse signup(@RequestBody AuthRequest request) {
        return respond(authService.signup(request));
    }

    @PostMapping("/login")
    public AuthResponse login(@RequestBody AuthRequest request) {
        return respond(authService.login(request));
    }

    private AuthResponse respond(User user) {
        return new AuthResponse(jwtUtil.generateToken(user.getId()), user);
    }
}
