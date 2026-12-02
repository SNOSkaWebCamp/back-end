package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthRateLimiterTests {

    private final AuthRateLimiter limiter = new AuthRateLimiter();

    @Test
    void verificationLimitFollowsEmailAcrossIps() {
        for (int attempt = 1; attempt <= 5; attempt++) {
            assertThat(limiter.checkVerification("192.0.2." + attempt, "user@example.com")).isZero();
        }
        assertThat(limiter.checkVerification("192.0.2.6", "USER@example.com")).isPositive();
        assertThat(limiter.checkVerification("192.0.2.6", "other@example.com")).isZero();
    }

    @Test
    void registrationLimitIsPerIpAndIndependentFromLogin() {
        String ip = "192.0.2.1";
        for (int attempt = 0; attempt < 5; attempt++) {
            assertThat(limiter.checkRegistration(ip)).isZero();
        }

        assertThat(limiter.checkRegistration(ip)).isBetween(1L, 60L);
        assertThat(limiter.checkRegistration("192.0.2.2")).isZero();
        assertThat(limiter.checkLogin(ip, "user@example.com")).isZero();
    }

    @Test
    void emailCaseSharesLoginAndResendLimits() {
        String ip = "192.0.2.1";
        for (int attempt = 0; attempt < 5; attempt++) {
            assertThat(limiter.checkLogin(ip, "user@example.com")).isZero();
        }

        assertThat(limiter.checkLogin(ip, "USER@example.com")).isPositive();
        assertThat(limiter.checkResend(ip, "user@example.com")).isZero();
        assertThat(limiter.checkResend("192.0.2.2", "USER@example.com")).isPositive();
    }
}
