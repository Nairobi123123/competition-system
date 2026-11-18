package com.comp.service;

import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class LoginAttemptService {

    private static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private final ConcurrentMap<String, Attempt> attempts = new ConcurrentHashMap<>();

    public boolean blocked(String username, String clientIp) {
        String key = key(username, clientIp);
        Attempt attempt = attempts.get(key);
        if (attempt == null) return false;
        if (attempt.startedAt.plus(WINDOW).isBefore(Instant.now())) {
            attempts.remove(key, attempt);
            return false;
        }
        return attempt.failures >= MAX_FAILURES;
    }

    public void failure(String username, String clientIp) {
        String key = key(username, clientIp);
        attempts.compute(key, (ignored, current) -> {
            Instant now = Instant.now();
            if (current == null || current.startedAt.plus(WINDOW).isBefore(now)) {
                return new Attempt(1, now);
            }
            return new Attempt(current.failures + 1, current.startedAt);
        });
    }

    public void success(String username, String clientIp) {
        attempts.remove(key(username, clientIp));
    }

    @Scheduled(fixedDelay = 600_000)
    public void purgeExpired() {
        Instant cutoff = Instant.now().minus(WINDOW);
        attempts.entrySet().removeIf(entry -> entry.getValue().startedAt.isBefore(cutoff));
    }

    private String key(String username, String clientIp) {
        return (username == null ? "" : username.trim().toLowerCase(Locale.ROOT))
                + "|" + (clientIp == null ? "unknown" : clientIp);
    }

    private record Attempt(int failures, Instant startedAt) {
    }
}
