package com.example.demo.service;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.Optional;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import com.example.demo.entity.JWTToken;
import com.example.demo.entity.User;
import com.example.demo.repository.JWTTokenRepository;
import com.example.demo.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

@Service
public class AuthService {
    private final Key signingKey;
    private final long jwtExpiration;
    private final UserRepository userRepository;
    private final JWTTokenRepository jwtTokenRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthService(UserRepository userRepository, JWTTokenRepository jwtTokenRepository,
            @Value("${jwt.secret}") String jwtSecret,
            @Value("${jwt.expiration:3600000}") long jwtExpiration) {
        this.userRepository = userRepository;
        this.jwtTokenRepository = jwtTokenRepository;
        if (jwtSecret == null || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 64)
            throw new IllegalArgumentException("JWT_SECRET must contain at least 64 bytes for HS512");
        if (jwtExpiration <= 0) throw new IllegalArgumentException("JWT_EXPIRATION must be positive");
        this.signingKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        this.jwtExpiration = jwtExpiration;
    }

    public User authenticate(String username, String password) {
        if (username == null || password == null) throw new RuntimeException("Invalid credentials");
        User user = userRepository.findByUsername(username)
                .or(() -> userRepository.findByEmail(username))
                .orElseThrow(() -> new RuntimeException("Invalid credentials"));
        if (!passwordEncoder.matches(password, user.getPassword()))
            throw new RuntimeException("Invalid credentials");
        return user;
    }

    public String generateToken(User user) {
        JWTToken existing = jwtTokenRepository.findByUserId(user.getUserId());
        if (existing != null) jwtTokenRepository.delete(existing);
        String token = Jwts.builder().setSubject(user.getUsername())
                .claim("role", user.getRole().name())
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + jwtExpiration))
                .signWith(signingKey, SignatureAlgorithm.HS512).compact();
        saveToken(user, token);
        return token;
    }

    public void saveToken(User user, String token) {
        jwtTokenRepository.save(new JWTToken(user, tokenHash(token),
                LocalDateTime.now().plusNanos(Math.multiplyExact(jwtExpiration, 1_000_000L))));
    }

    public void logout(User user) {
        if (user != null) jwtTokenRepository.deleteByUserId(user.getUserId());
    }

    private String tokenHash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to hash session token", e);
        }
    }

    public boolean validateToken(String token) {
        try {
            Jwts.parserBuilder().setSigningKey(signingKey).build().parseClaimsJws(token);
            Optional<JWTToken> stored = jwtTokenRepository.findByToken(tokenHash(token));
            return stored.isPresent() && stored.get().getExpiresAt().isAfter(LocalDateTime.now());
        } catch (Exception ignored) {
            return false;
        }
    }

    public String extractUsername(String token) {
        return Jwts.parserBuilder().setSigningKey(signingKey).build()
                .parseClaimsJws(token).getBody().getSubject();
    }
}
