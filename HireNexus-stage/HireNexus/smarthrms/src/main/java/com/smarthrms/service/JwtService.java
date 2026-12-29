package com.smarthrms.service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

@Service
public class JwtService {
    @Value("${app.jwt.secret}")
    private String secret;
    @Value("${app.jwt.expiration}")
    private long expiration;

    private SecretKeySpec key() {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32)
            throw new IllegalStateException("JWT signing secret must be at least 32 bytes");
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }
    public String generateToken(String email) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().subject(email).issuedAt(now)
            .expiresAt(now.plusMillis(expiration)).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        return new NimbusJwtEncoder(new ImmutableSecret<>(key()))
            .encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
    private Jwt parse(String token) {
        if (token == null || token.length() > 8192 ||
            !token.matches("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+"))
            throw new JwtException("Invalid signed token");
        var decoder = NimbusJwtDecoder.withSecretKey(key()).macAlgorithm(MacAlgorithm.HS256).build();
        var jwt = decoder.decode(token);
        if (jwt.getSubject() == null || jwt.getSubject().isBlank() ||
            jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(Instant.now()))
            throw new JwtException("Invalid or expired token");
        return jwt;
    }
    public String extractEmail(String token) { return parse(token).getSubject(); }
    public boolean isTokenValid(String token, String email) { return parse(token).getSubject().equals(email); }
}
