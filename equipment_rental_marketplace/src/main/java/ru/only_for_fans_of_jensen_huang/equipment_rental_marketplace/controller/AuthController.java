package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.*;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service.AuthRateLimiter;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final AuthRateLimiter authRateLimiter;

    public AuthController(AuthService authService, AuthRateLimiter authRateLimiter) {
        this.authService = authService;
        this.authRateLimiter = authRateLimiter;
    }

    @PostMapping("/register")
    public ResponseEntity<Void> register(@Valid @RequestBody RegisterRequest request,
                                         HttpServletRequest servletRequest) {
        long retryAfter = authRateLimiter.checkRegistration(servletRequest.getRemoteAddr());
        if (retryAfter > 0) {
            return tooManyRequests(retryAfter);
        }
        authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request,  HttpServletRequest servletRequest) {

        long retryAfter = authRateLimiter.checkLogin(
                servletRequest.getRemoteAddr(), request.email());

        if (retryAfter > 0) {
            return tooManyRequests(retryAfter);
        }


        String accessToken = authService.login(request);

        return ResponseEntity.ok(new LoginResponse(accessToken));
    }
    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return authService.me(jwt.getSubject());
    }

    @GetMapping("/verify-email")
    public ResponseEntity<Void> verifyEmail(@RequestParam("token") String token) {
        authService.verifyEmail(token);
        return ResponseEntity.noContent().build();
    }
    @PostMapping("/resend-verification")
    public ResponseEntity<Void> resendVerification(
            @Valid @RequestBody ResendVerificationRequest request,
            HttpServletRequest servletRequest
    ) {
        long retryAfter = authRateLimiter.checkResend(
                servletRequest.getRemoteAddr(), request.email());

        if (retryAfter > 0) {
            return tooManyRequests(retryAfter);
        }

        authService.resendVerification(request.email());
        return ResponseEntity.accepted().build();
    }

    private static <T> ResponseEntity<T> tooManyRequests(long retryAfter) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter))
                .build();
    }
}
