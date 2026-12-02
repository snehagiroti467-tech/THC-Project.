package com.thc.auth;

import com.thc.auth.dto.AuthResponse;
import com.thc.auth.dto.LoginRequest;
import com.thc.auth.dto.RegisterRequest;
import com.thc.auth.dto.UserSummaryDto;
import com.thc.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication & Identity (J23-E02)", description = "User registration, JWT login, and session profile")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a Patient, Doctor, or Admin account (FR-2.1)")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate credentials and issue JWT (FR-2.1)")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Fetch current authenticated user summary")
    public ResponseEntity<UserSummaryDto> me() {
        return ResponseEntity.ok(authService.getCurrentUser(SecurityUtils.currentUser().getUserId()));
    }
}
