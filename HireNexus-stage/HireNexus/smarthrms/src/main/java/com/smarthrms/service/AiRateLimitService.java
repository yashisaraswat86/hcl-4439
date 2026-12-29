
package com.smarthrms.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;

@Service
public class AiRateLimitService {

    private final int requestsPerMinute;
    private final int dailyLimit;

    private final Cache<String, Deque<Long>> userRequests =
            Caffeine.newBuilder()
                    .expireAfterAccess(Duration.ofMinutes(2))
                    .build();

    private LocalDate currentDate =
            LocalDate.now(ZoneOffset.UTC);

    private int dailyRequests = 0;

    public AiRateLimitService(
            @Value("${app.ai.rate-limit.requests-per-minute:5}")
            int requestsPerMinute,

            @Value("${app.ai.rate-limit.daily-limit:50}")
            int dailyLimit) {

        if (requestsPerMinute <= 0 || dailyLimit <= 0) {
            throw new IllegalArgumentException(
                    "AI limits must be positive"
            );
        }

        this.requestsPerMinute = requestsPerMinute;
        this.dailyLimit = dailyLimit;
    }

    public synchronized void checkUserLimit(String email) {

        long now = System.nanoTime();

        long window = Duration.ofMinutes(1).toNanos();

        Deque<Long> requests = userRequests.get(
                email,
                key -> new ArrayDeque<>()
        );

        while (!requests.isEmpty()
                && now - requests.peekFirst() >= window) {

            requests.removeFirst();
        }

        if (requests.size() >= requestsPerMinute) {

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many AI requests. Please try again later."
            );
        }

        requests.addLast(now);
    }

    public synchronized void checkDailyLimit() {

        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        if (!today.equals(currentDate)) {

            currentDate = today;
            dailyRequests = 0;
        }

        if (dailyRequests >= dailyLimit) {

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Daily AI usage limit reached."
            );
        }

        dailyRequests++;
    }
}
