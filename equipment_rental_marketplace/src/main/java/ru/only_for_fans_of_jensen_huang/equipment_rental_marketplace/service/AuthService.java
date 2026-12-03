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

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    private final VerificationEmailService verificationEmailService;
    private final JwtService jwtService;
    private final SecretKey jwtSecretKey;

    private String hashCode(String email, String code) {
        return signVerificationValue("email-verification:" + email + ":" + code);
    }

    private String verificationToken(User user) {
        return signVerificationValue("email-verification-session:" + user.getEmail() + ":" + user.getPasswordHash());
    }

    private String signVerificationValue(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(jwtSecretKey);
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Не удалось вычислить хеш кода подтверждения", ex);
        }
    }

    private boolean matchesVerificationToken(User user, String token) {
        return !user.isEmailVerified() && MessageDigest.isEqual(
                verificationToken(user).getBytes(StandardCharsets.US_ASCII),
                token.getBytes(StandardCharsets.US_ASCII));
    }

    public String duplicateRegistrationToken() {
        byte[] random = new byte[32];
        SECURE_RANDOM.nextBytes(random);
        return HexFormat.of().formatHex(random);
    }

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       VerificationEmailService verificationEmailService, JwtService jwtService,
                       SecretKey jwtSecretKey) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.verificationEmailService = verificationEmailService;
        this.jwtService = jwtService;
        this.jwtSecretKey = jwtSecretKey;
    }

    @Transactional
    public String register(RegisterRequest request) {
        String email = EmailAddress.normalize(request.email());
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Пароль должен занимать не больше 72 байт в UTF-8");
        }

        User user = userRepository.findByEmailForUpdate(email).orElse(null);
        if (user != null && (user.isEmailVerified() || user.hasActiveRegistration(Instant.now()))) {
            return duplicateRegistrationToken();
        }

        String passwordHash = passwordEncoder.encode(request.password());
        String role = request.role().toLowerCase(Locale.ROOT);
        if (user == null) {
            user = new User(request.name(), email, passwordHash, role);
        } else {
            user.restartRegistration(request.name(), passwordHash, role);
        }

        String code = generateVerificationCode();
        user.setEmailVerificationToken(hashCode(email, code), Instant.now().plus(CODE_LIFETIME));
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException violation
                    && "users_email_uq".equals(violation.getConstraintName())) {
                throw new DuplicateRegistrationException(ex);
            }
            throw ex;
        }

        sendVerificationEmail(email, code);
        return verificationToken(user);
    }

    public static final class DuplicateRegistrationException extends RuntimeException {
        private DuplicateRegistrationException(Throwable cause) {
            super(cause);
        }
    }

    private void sendVerificationEmail(String email, String code) {
        try {
            verificationEmailService.sendVerificationEmail(email, code);
        } catch (MailException ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Не удалось отправить письмо. Повторите попытку позже", ex);
        }
    }

    private static String generateVerificationCode() {
        return String.format(Locale.ROOT, "%08d", SECURE_RANDOM.nextInt(100_000_000));
    }

    @Transactional
    public void resendVerification(String email, String verificationToken) {
        String normalizedEmail = EmailAddress.normalize(email);
        User user = userRepository.findByEmailForUpdate(normalizedEmail)
                .filter(candidate -> matchesVerificationToken(candidate, verificationToken))
                .orElse(null);
        if (user == null || !user.hasActiveRegistration(Instant.now())) {
            return;
        }
        String code = generateVerificationCode();
        user.replaceVerificationCode(hashCode(normalizedEmail, code));
        sendVerificationEmail(normalizedEmail, code);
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
            var pending = new ResponseStatusException(HttpStatus.FORBIDDEN, "Подтвердите ваш email");
            pending.getBody().setProperty("verificationToken", verificationToken(user));
            throw pending;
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
    public String verifyEmail(String email, String code, String verificationToken) {
        String normalizedEmail = EmailAddress.normalize(email);
        User user = userRepository.findByEmailForUpdate(normalizedEmail)
                .filter(candidate -> matchesVerificationToken(candidate, verificationToken))
                .orElseThrow(AuthService::invalidVerificationCode);
        String tokenHash = hashCode(normalizedEmail, code);
        if (!user.acceptsVerificationCode(tokenHash, Instant.now())) {
            throw invalidVerificationCode();
        }
        user.confirmEmail();
        return jwtService.issueToken(user.getId().toString());
    }

    private static ResponseStatusException invalidVerificationCode() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Код недействителен или срок его действия истёк");
    }
}
