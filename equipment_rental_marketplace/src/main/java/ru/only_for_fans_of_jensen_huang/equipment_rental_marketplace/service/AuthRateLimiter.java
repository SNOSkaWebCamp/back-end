package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Service;

@Service
public class AuthRateLimiter {


    private static final long RESEND_IP_WINDOW = TimeUnit.MINUTES.toNanos(15);
    private static final long RESEND_EMAIL_COOLDOWN = TimeUnit.MINUTES.toNanos(1);
    private static final int RESEND_IP_LIMIT = 10;
    private static final int MAX_RESEND_IPS = 1_000;
    private static final int MAX_RESEND_EMAILS = 10_000;

    private final Map<String, Integer> resendAttemptsByIp = new HashMap<>();
    private final Map<String, Long> lastResendByEmail = new HashMap<>();
    private long resendWindowStartedAt = System.nanoTime();
    private static final long WINDOW_NANOS = TimeUnit.MINUTES.toNanos(1);
    private static final int IP_LIMIT = 30;
    private static final int IP_EMAIL_LIMIT = 5;
    private static final int REGISTER_IP_LIMIT = 5;
    private static final int MAX_TRACKED_IPS = 1_000;
    private static final int MAX_TRACKED_PAIRS = 10_000;

    private final Map<String, Integer> attemptsByIp = new HashMap<>();
    private final Map<LoginKey, Integer> attemptsByPair = new HashMap<>();
    private final Map<String, Integer> verificationsByEmail = new HashMap<>();
    private final Map<String, Integer> registrationsByIp = new HashMap<>();
    private long windowStartedAt = System.nanoTime();

    private long refreshAttemptWindow() {
        long now = System.nanoTime();
        long elapsed = now - windowStartedAt;

        if (elapsed >= WINDOW_NANOS) {
            attemptsByIp.clear();
            attemptsByPair.clear();
            verificationsByEmail.clear();
            registrationsByIp.clear();
            windowStartedAt = now;
            elapsed = 0;
        }

        return retryAfterSeconds(WINDOW_NANOS - elapsed);
    }

    public synchronized long checkRegistration(String ip) {
        long retryAfter = refreshAttemptWindow();
        int attempts = registrationsByIp.getOrDefault(ip, 0);
        if (attempts >= REGISTER_IP_LIMIT
                || (attempts == 0 && registrationsByIp.size() >= MAX_TRACKED_IPS)) {
            return retryAfter;
        }
        registrationsByIp.put(ip, attempts + 1);
        return 0;
    }

    public synchronized long checkLogin(String ip, String email) {
        long retryAfter = refreshAttemptWindow();

        int ipAttempts = attemptsByIp.getOrDefault(ip, 0);
        if (ipAttempts >= IP_LIMIT
                || (ipAttempts == 0 && attemptsByIp.size() >= MAX_TRACKED_IPS)) {
            return retryAfter;
        }
        attemptsByIp.put(ip, ipAttempts + 1);

        var key = new LoginKey(ip, EmailAddress.normalize(email));
        int pairAttempts = attemptsByPair.getOrDefault(key, 0);
        if (pairAttempts >= IP_EMAIL_LIMIT
                || (pairAttempts == 0 && attemptsByPair.size() >= MAX_TRACKED_PAIRS)) {
            return retryAfter;
        }
        attemptsByPair.put(key, pairAttempts + 1);

        return 0;
    }
    public synchronized long checkVerification(String ip, String email) {
        long ipRetryAfter = checkLogin(ip, email);
        if (ipRetryAfter > 0) {
            return ipRetryAfter;
        }

        String normalizedEmail = EmailAddress.normalize(email);
        int attempts = verificationsByEmail.getOrDefault(normalizedEmail, 0);
        if (attempts >= IP_EMAIL_LIMIT
                || (attempts == 0 && verificationsByEmail.size() >= MAX_TRACKED_PAIRS)) {
            return Math.max(1, retryAfterSeconds(WINDOW_NANOS - (System.nanoTime() - windowStartedAt)));
        }
        verificationsByEmail.put(normalizedEmail, attempts + 1);
        return 0;
    }

    public synchronized long checkResend(String ip, String email) {
        String normalizedEmail = EmailAddress.normalize(email);
        long now = System.nanoTime();
        long elapsed = now - resendWindowStartedAt;

        if (elapsed >= RESEND_IP_WINDOW) {
            resendAttemptsByIp.clear();
            resendWindowStartedAt = now;
            elapsed = 0;
        }

        int attempts = resendAttemptsByIp.getOrDefault(ip, 0);
        if (attempts >= RESEND_IP_LIMIT
                || (attempts == 0 && resendAttemptsByIp.size() >= MAX_RESEND_IPS)) {
            return retryAfterSeconds(RESEND_IP_WINDOW - elapsed);
        }
        resendAttemptsByIp.put(ip, attempts + 1);

        Long lastResend = lastResendByEmail.get(normalizedEmail);
        if (lastResend != null && now - lastResend < RESEND_EMAIL_COOLDOWN) {
            return retryAfterSeconds(RESEND_EMAIL_COOLDOWN - (now - lastResend));
        }

        if (lastResendByEmail.size() >= MAX_RESEND_EMAILS) {
            lastResendByEmail.values().removeIf(
                    timestamp -> now - timestamp >= RESEND_EMAIL_COOLDOWN);
            if (lastResendByEmail.size() >= MAX_RESEND_EMAILS) {
                return retryAfterSeconds(RESEND_EMAIL_COOLDOWN);
            }
        }

        lastResendByEmail.put(normalizedEmail, now);
        return 0;
    }

    private static long retryAfterSeconds(long remainingNanos) {
        return TimeUnit.NANOSECONDS.toSeconds(remainingNanos - 1) + 1;
    }
    private record LoginKey(String ip, String email) {
    }
}
