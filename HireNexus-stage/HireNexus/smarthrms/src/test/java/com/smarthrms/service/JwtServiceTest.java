package com.smarthrms.service;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {
    private JwtService service(long ttl, String secret) {
        var jwt = new JwtService();
        ReflectionTestUtils.setField(jwt, "secret", secret);
        ReflectionTestUtils.setField(jwt, "expiration", ttl);
        return jwt;
    }
    private final String testKey = "test-only-" + "0".repeat(40);
    @Test void signedTokenRoundTrips() {
        var s=service(60000,testKey);
        var token=s.generateToken("candidate@example.test");
        assertEquals("candidate@example.test",s.extractEmail(token));
        assertTrue(s.isTokenValid(token,"candidate@example.test"));
        assertFalse(s.isTokenValid(token,"another@example.test"));
    }
    @Test void wrongKeyRejected() {
        var s=service(60000,testKey);
        var token=s.generateToken("candidate@example.test");
        assertThrows(JwtException.class,()->service(60000,"1".repeat(48)).extractEmail(token));
    }
    @Test void expiredRejected() {
        var s=service(60000,testKey);
        var now=Instant.now();
        var claims=JwtClaimsSet.builder()
            .subject("candidate@example.test")
            .issuedAt(now.minusSeconds(600))
            .expiresAt(now.minusSeconds(300))
            .build();
        var header=JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        var key=new SecretKeySpec(testKey.getBytes(StandardCharsets.UTF_8),"HmacSHA256");
        var expiredToken=new NimbusJwtEncoder(new ImmutableSecret<>(key))
            .encode(JwtEncoderParameters.from(header,claims)).getTokenValue();
        assertThrows(JwtException.class,()->s.extractEmail(expiredToken));
    }
    @Test void malformedRejected() {
        var s=service(60000,testKey);
        assertThrows(JwtException.class,()->s.extractEmail("malformed"));
        assertThrows(JwtException.class,()->s.extractEmail("a".repeat(8193)));
    }
}
