package com.radhika.shop.web;

import com.radhika.shop.dto.Dtos.AuthResponse;
import com.radhika.shop.dto.Dtos.LoginRequest;
import com.radhika.shop.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
