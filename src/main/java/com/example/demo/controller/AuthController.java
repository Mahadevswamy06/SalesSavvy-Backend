package com.example.demo.controller;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.example.demo.dto.LoginRequest;
import com.example.demo.entity.User;
import com.example.demo.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@CrossOrigin(origins = "${FRONTEND_ORIGIN:http://localhost:5174}", allowCredentials = "true")
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final long jwtExpiration;
    private final boolean cookieSecure;
    private final String cookieSameSite;

    public AuthController(AuthService authService,
            @Value("${jwt.expiration:3600000}") long jwtExpiration,
            @Value("${cookie.secure:false}") boolean cookieSecure,
            @Value("${cookie.same-site:Lax}") String cookieSameSite) {
        this.authService = authService;
        this.jwtExpiration = jwtExpiration;
        this.cookieSecure = cookieSecure;
        this.cookieSameSite = cookieSameSite;
        if (!"Lax".equalsIgnoreCase(cookieSameSite)
                && !"Strict".equalsIgnoreCase(cookieSameSite)
                && !"None".equalsIgnoreCase(cookieSameSite)) {
            throw new IllegalArgumentException("COOKIE_SAME_SITE must be Lax, Strict, or None");
        }
        if ("None".equalsIgnoreCase(cookieSameSite) && !cookieSecure) {
            throw new IllegalArgumentException("SameSite=None requires COOKIE_SECURE=true");
        }
        if (jwtExpiration <= 0) throw new IllegalArgumentException("JWT_EXPIRATION must be positive");
    }

    private String cookie(String value, long maxAgeSeconds) {
        return "authToken=" + value + "; HttpOnly; Path=/; Max-Age=" + maxAgeSeconds
                + "; SameSite=" + cookieSameSite + (cookieSecure ? "; Secure" : "");
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest loginRequest, HttpServletResponse response) {
        try {
            if (loginRequest.getUsername() == null || loginRequest.getPassword() == null
                    || loginRequest.getUsername().isBlank() || loginRequest.getPassword().isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Username and password are required"));
            }
            User user = authService.authenticate(loginRequest.getUsername().trim(), loginRequest.getPassword());
            String token = authService.generateToken(user);
            response.addHeader("Set-Cookie", cookie(token, jwtExpiration / 1000));
            return ResponseEntity.ok(Map.of("message", "Login successful", "userId", user.getUserId(),
                    "username", user.getUsername(), "role", user.getRole().name()));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid username or password"));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request, HttpServletResponse response) {
        User user = (User) request.getAttribute("authenticatedUser");
        if (user != null) authService.logout(user);
        response.addHeader("Set-Cookie", cookie("", 0));
        return ResponseEntity.ok(Map.of("message", "Logout successful"));
    }
}
