
package com.smarthrms.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.function.Supplier;

@Service
public class AiCacheService {

    private final Cache<String, String> cache;

    public AiCacheService(

            @Value("${app.ai.cache.expiration-minutes:30}")
            long expirationMinutes,

            @Value("${app.ai.cache.maximum-size:100}")
            long maximumSize) {

        cache = Caffeine.newBuilder()
                .expireAfterWrite(
                        Duration.ofMinutes(expirationMinutes)
                )
                .maximumSize(maximumSize)
                .build();
    }

    public String getOrGenerate(
            String email,
            String model,
            String prompt,
            Supplier<String> generator) {

        String key = createKey(email, model, prompt);

        return cache.get(
                key,
                ignored -> generator.get()
        );
    }

    private String createKey(
            String email,
            String model,
            String prompt) {

        String input = email + "\n"
                + model + "\n"
                + prompt;

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    input.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {

            throw new IllegalStateException(
                    "Unable to generate cache key",
                    e
            );
        }
    }
}

