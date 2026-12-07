package com.smarthrms.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.AnonymousAuthenticationToken;

import org.springframework.stereotype.Service;

import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
public class GeminiService {

    private static final Logger logger =
            LoggerFactory.getLogger(GeminiService.class);

    private final RestClient restClient;
    private final String model;
    private final String apiKey;

    private final AiRateLimitService rateLimitService;
    private final AiCacheService cacheService;

    public GeminiService(

            @Qualifier("geminiRestClient")
            RestClient restClient,

            @Value("${app.ai.model}")
            String model,

            @Value("${app.ai.api-key}")
            String apiKey,

            AiRateLimitService rateLimitService,
            AiCacheService cacheService) {

        this.restClient = restClient;
        this.model = model;
        this.apiKey = apiKey;

        this.rateLimitService = rateLimitService;
        this.cacheService = cacheService;
    }

    public String generateContent(String prompt) {

        if (apiKey.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI service is not configured"
            );
        }

        if (prompt == null || prompt.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Prompt cannot be empty"
            );
        }

        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof
                AnonymousAuthenticationToken) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        String email = authentication.getName();

        rateLimitService.checkUserLimit(email);

        return cacheService.getOrGenerate(
                email,
                model,
                prompt,
                () -> {

                    rateLimitService.checkDailyLimit();

                    return callGemini(prompt);
                }
        );
    }

    private String callGemini(String prompt) {

        Map<String, Object> request = Map.of(

                "contents", List.of(

                        Map.of("parts", List.of(

                                Map.of("text", prompt)
                        ))
                ),

                "generationConfig", Map.of(

                        "temperature", 0.2,
                        "maxOutputTokens", 4096
                )
        );

        try {

            GeminiResponse response = restClient.post()

                    .uri(
                            "/v1beta/models/{model}:generateContent",
                            model
                    )

                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(GeminiResponse.class);

            if (response == null
                    || response.candidates() == null
                    || response.candidates().isEmpty()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "No response received from AI"
                );
            }

            Candidate candidate =
                    response.candidates().getFirst();

            if (!"STOP".equals(candidate.finishReason())) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "AI response was incomplete or blocked"
                );
            }

            StringBuilder result = new StringBuilder();

            Content content = candidate.content();

            if (content != null && content.parts() != null) {

                for (Part part : content.parts()) {

                    if (part.text() != null
                            && !Boolean.TRUE.equals(part.thought())) {

                        result.append(part.text());
                    }
                }
            }

            if (result.toString().isBlank()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "AI returned an empty response"
                );
            }

            return result.toString();

        } catch (RestClientResponseException e) {

            int status = e.getStatusCode().value();

            logger.error(
                    "Gemini API request failed. Status: {}, Model: {}",
                    status,
                    model
            );

            if (status == 429) {

                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "AI usage limit reached. Try again later."
                );
            }

            if (status == 401 || status == 403) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Gemini API authentication or permission failed"
                );
            }

            if (status == 404) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Configured Gemini model or endpoint is unavailable"
                );
            }

            if (status == 400) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Gemini rejected the API request"
                );
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "AI provider request failed"
            );

        } catch (RestClientException e) {

            logger.error(
                    "Gemini connection or client failure. Type: {}",
                    e.getClass().getSimpleName()
            );

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to connect to AI service"
            );
        }
    }

    public record GeminiResponse(
            List<Candidate> candidates
    ) {}

    public record Candidate(
            Content content,
            String finishReason
    ) {}

    public record Content(
            List<Part> parts
    ) {}

    public record Part(
            String text,
            Boolean thought
    ) {}
}