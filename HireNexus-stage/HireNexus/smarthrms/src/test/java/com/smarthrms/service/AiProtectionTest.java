package com.smarthrms.service;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class AiProtectionTest {
    @Test void sixthRequestBlockedAndOtherUserAllowed() {
        var limiter = new AiRateLimitService(5, 50);
        for (int i=0; i<5; i++) limiter.checkUserLimit("a@example.com");
        assertEquals(429, assertThrows(ResponseStatusException.class,
                () -> limiter.checkUserLimit("a@example.com")).getStatusCode().value());
        assertDoesNotThrow(() -> limiter.checkUserLimit("b@example.com"));
    }
    @Test void dailyLimitBlocksNextAttempt() {
        var limiter = new AiRateLimitService(5, 2);
        limiter.checkDailyLimit(); limiter.checkDailyLimit();
        assertEquals(429, assertThrows(ResponseStatusException.class,
                limiter::checkDailyLimit).getStatusCode().value());
    }
    @Test void invalidLimitsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new AiRateLimitService(0, 50));
    }
    @Test void cacheReusesIdenticalPromptAndSeparatesUsersModelsAndPrompts() {
        var cache = new AiCacheService(30, 100);
        var calls = new AtomicInteger();
        java.util.function.Supplier<String> generator = () -> "response-" + calls.incrementAndGet();
        assertEquals("response-1", cache.getOrGenerate("a", "m", "p", generator));
        assertEquals("response-1", cache.getOrGenerate("a", "m", "p", generator));
        assertEquals("response-2", cache.getOrGenerate("b", "m", "p", generator));
        assertEquals("response-3", cache.getOrGenerate("a", "m2", "p", generator));
        assertEquals("response-4", cache.getOrGenerate("a", "m", "p2", generator));
        assertEquals(4, calls.get());
    }
    @Test void failedGenerationIsNotCached() {
        var cache = new AiCacheService(30, 100);
        assertThrows(IllegalStateException.class, () -> cache.getOrGenerate("a", "m", "p", () -> {throw new IllegalStateException();}));
        assertEquals("ok", cache.getOrGenerate("a", "m", "p", () -> "ok"));
    }
}

