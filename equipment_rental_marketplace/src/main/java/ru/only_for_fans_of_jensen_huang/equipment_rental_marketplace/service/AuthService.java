package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;


import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.LoginRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.MeResponse;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.RegisterRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.User;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.UserRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final VerificationEmailService verificationEmailService;
    private final JwtService jwtService;

    private static String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 недоступен", e);
        }
    }

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       VerificationEmailService verificationEmailService, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.verificationEmailService = verificationEmailService;
        this.jwtService = jwtService;
    }

    @Transactional
    public void register(RegisterRequest request) {
        String email = EmailAddress.normalize(request.email());
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Пароль должен занимать не больше 72 байт в UTF-8");
        }

        if (userRepository.existsByEmail(email)) {
            return;
        }

        String passwordHash = passwordEncoder.encode(request.password());
        User user = new User(
                request.name(),
                email,
                passwordHash,
                request.role().toLowerCase(Locale.ROOT));

        String token = generateVerificationToken();
        Instant expiresAt = Instant.now().plus(Duration.ofHours(24));
        user.setEmailVerificationToken(hashToken(token), expiresAt);
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException violation
                    && "users_email_uq".equals(violation.getConstraintName())) {
                throw new DuplicateRegistrationException(ex);
            }
            throw ex;
        }

        sendVerificationEmail(email, token);
    }

    public static final class DuplicateRegistrationException extends RuntimeException {
        private DuplicateRegistrationException(Throwable cause) {
            super(cause);
        }
    }

    private void sendVerificationEmail(String email, String token) {
        try {
            verificationEmailService.sendVerificationEmail(email, token);
        } catch (MailException ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Не удалось отправить письмо. Повторите попытку позже", ex);
        }
    }

    private static String generateVerificationToken() {
        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);
    }

    @Transactional
    public void resendVerification(String email) {
        String normalizedEmail = EmailAddress.normalize(email);
        String token = generateVerificationToken();
        Instant expiresAt = Instant.now().plus(Duration.ofHours(24));

        int updated = userRepository.replaceVerificationToken(
                normalizedEmail, hashToken(token), expiresAt);

        if (updated == 1) {
            sendVerificationEmail(normalizedEmail, token);
        }
    }


    public String login(LoginRequest request) {
        User user = userRepository.findByEmail(EmailAddress.normalize(request.email()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Неверный email или пароль"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Неверный email или пароль");
        }
        if (!user.isEmailVerified()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Подтвердите ваш email");
        }
        return jwtService.issueToken(user.getId().toString());
    }

    public MeResponse me(String subject) {
        User user = requireUser(subject);

        return new MeResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isEmailVerified());
    }
    User requireUser(String subject) {
        long userId;
        try {
            userId = Long.parseLong(subject);
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Некорректный идентификатор в токене");
        }

        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Пользователь не найден"));
    }

    @Transactional
    public void verifyEmail(String token, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Пароль должен занимать не больше 72 байт в UTF-8");
        }
        String tokenHash = hashToken(token);
        if (!userRepository.existsByVerificationTokenHashAndVerificationTokenExpiresAtAfterAndEmailVerifiedFalse(
                tokenHash, Instant.now())) {
            throw invalidVerificationLink();
        }
        String passwordHash = passwordEncoder.encode(password);
        if (userRepository.confirmEmail(tokenHash, Instant.now(), passwordHash) == 0) {
            throw invalidVerificationLink();
        }
    }

    private static ResponseStatusException invalidVerificationLink() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Ссылка недействительна или истекла");
    }
}
