package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Авторизация", description = "Управление учётной записью и токеном доступа.")
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT",
        description = "Вставьте accessToken из ответа на вход. Swagger добавит префикс Bearer.")
public class AuthController {
    private final AuthService authService;
    private final AuthRateLimiter authRateLimiter;

    public AuthController(AuthService authService, AuthRateLimiter authRateLimiter) {
        this.authService = authService;
        this.authRateLimiter = authRateLimiter;
    }

    @PostMapping("/register")
    @Operation(summary = "Зарегистрировать пользователя",
            description = "Создаёт учётную запись арендатора или владельца и отправляет код на почту.",
            responses = {
                    @ApiResponse(responseCode = "202", description = "Запрос обработан.",
                            content = @Content(mediaType = "application/json",
                                    schema = @Schema(implementation = VerificationSessionResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Поля запроса не прошли проверку.", content = @Content),
                    @ApiResponse(responseCode = "429", description = "Слишком много попыток регистрации.", content = @Content,
                            headers = @Header(name = HttpHeaders.RETRY_AFTER, description = "Сколько секунд ждать до повтора.",
                                    schema = @Schema(type = "integer"))),
                    @ApiResponse(responseCode = "503", description = "Не удалось отправить письмо.", content = @Content)
            })
    public ResponseEntity<VerificationSessionResponse> register(@Valid @RequestBody RegisterRequest request,
                                         HttpServletRequest servletRequest) {
        long retryAfter = authRateLimiter.checkRegistration(servletRequest.getRemoteAddr());
        if (retryAfter > 0) {
            return tooManyRequests(retryAfter);
        }
        String verificationToken;
        try {
            verificationToken = authService.register(request);
        } catch (AuthService.DuplicateRegistrationException ignored) {
            verificationToken = authService.duplicateRegistrationToken();
        }
        return ResponseEntity.accepted().body(new VerificationSessionResponse(verificationToken));
    }

    @PostMapping("/login")
    @Operation(summary = "Войти в учётную запись",
            description = "Проверяет почту и пароль. После подтверждения почты выдаёт JWT на 15 минут.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Вход выполнен.",
                            content = @Content(mediaType = "application/json", schema = @Schema(implementation = LoginResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Поля запроса не прошли проверку.", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Неверный адрес почты или пароль.", content = @Content),
                    @ApiResponse(responseCode = "403", description = "Адрес почты ещё не подтверждён.", content = @Content),
                    @ApiResponse(responseCode = "429", description = "Слишком много попыток входа.", content = @Content,
                            headers = @Header(name = HttpHeaders.RETRY_AFTER, description = "Сколько секунд ждать до повтора.",
                                    schema = @Schema(type = "integer")))
            })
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
    @Operation(summary = "Получить свой профиль",
            description = "Возвращает профиль пользователя, которому выдан токен доступа.",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Профиль найден.",
                            content = @Content(mediaType = "application/json", schema = @Schema(implementation = MeResponse.class))),
                    @ApiResponse(responseCode = "401", description = "Токен отсутствует, недействителен или учётная запись не найдена.",
                            content = @Content)
            })
    public MeResponse me(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return authService.me(jwt.getSubject());
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Подтвердить адрес электронной почты",
            description = "Подтверждает адрес по одноразовому коду из письма и выдаёт JWT. Код действует 10 минут.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Адрес подтверждён. Вход выполнен.",
                            content = @Content(mediaType = "application/json", schema = @Schema(implementation = LoginResponse.class))),
                    @ApiResponse(responseCode = "400", description = "Код отсутствует, недействителен, использован или просрочен.",
                            content = @Content),
                    @ApiResponse(responseCode = "429", description = "Слишком много попыток подтверждения.",
                            headers = @Header(name = HttpHeaders.RETRY_AFTER, schema = @Schema(type = "integer")),
                            content = @Content)
            })
    public ResponseEntity<LoginResponse> verifyEmail(
            @Valid @RequestBody VerifyEmailRequest request, HttpServletRequest servletRequest) {
        long retryAfter = authRateLimiter.checkVerification(servletRequest.getRemoteAddr(), request.email());
        if (retryAfter > 0) {
            return tooManyRequests(retryAfter);
        }
        String accessToken = authService.verifyEmail(request.email(), request.code(), request.verificationToken());
        return ResponseEntity.ok(new LoginResponse(accessToken));
    }
    @PostMapping("/resend-verification")
    @Operation(summary = "Повторить отправку письма",
            description = "В течение активной регистрации заменяет код, сохраняя исходный срок подтверждения. "
                    + "Для просроченной регистрации, неизвестного или уже подтверждённого адреса также возвращает 202.",
            responses = {
                    @ApiResponse(responseCode = "202", description = "Запрос обработан.", content = @Content),
                    @ApiResponse(responseCode = "400", description = "Некорректный адрес электронной почты.", content = @Content),
                    @ApiResponse(responseCode = "429", description = "Слишком много запросов на повторную отправку.", content = @Content,
                            headers = @Header(name = HttpHeaders.RETRY_AFTER, description = "Сколько секунд ждать до повтора.",
                                    schema = @Schema(type = "integer"))),
                    @ApiResponse(responseCode = "503", description = "Не удалось отправить письмо.", content = @Content)
            })
    public ResponseEntity<Void> resendVerification(
            @Valid @RequestBody ResendVerificationRequest request,
            HttpServletRequest servletRequest
    ) {
        long retryAfter = authRateLimiter.checkResend(
                servletRequest.getRemoteAddr(), request.email());

        if (retryAfter > 0) {
            return tooManyRequests(retryAfter);
        }

        authService.resendVerification(request.email(), request.verificationToken());
        return ResponseEntity.accepted().build();
    }

    private static <T> ResponseEntity<T> tooManyRequests(long retryAfter) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter))
                .build();
    }
}
