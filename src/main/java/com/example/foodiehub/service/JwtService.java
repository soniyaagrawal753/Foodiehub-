package com.example.foodiehub.service;

import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {
    private static final String BOOT_ID_CLAIM = "bid";

    @Value("${jwt.secret}")
    private String secretKey;

    private final String bootId = UUID.randomUUID().toString();

    @PostConstruct
    void validateSecret() {
        if (secretKey == null || secretKey.isBlank()) {
            throw new IllegalStateException(
                    "JWT_SECRET is required. Set it in the environment or application-local.properties.");
        }
        byte[] keyBytes = Decoders.BASE64.decode(secretKey.trim());
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must decode to at least 32 bytes.");
        }
    }

    // Generate secret key
    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey.trim());
        return Keys.hmacShaKeyFor(keyBytes);
    }

    // Generate JWT token
    public String generateToken(String email) {
        return Jwts.builder()
                .subject(email)
                .claim(BOOT_ID_CLAIM, bootId)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 86400000))
                .signWith(getSigningKey())
                .compact();
    }

    // Extract email from token
    public String extractUsername(String token) {
        return extractClaims(token).getSubject();
    }

    private Claims extractClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    // Validate token
    public boolean isTokenValid(String token, String email) {
        Claims claims = extractClaims(token);
        String tokenEmail = claims.getSubject();
        String tokenBootId = claims.get(BOOT_ID_CLAIM, String.class);
        return email != null
                && email.equals(tokenEmail)
                && bootId.equals(tokenBootId);
    }
}