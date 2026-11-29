package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;


import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.LoginRequest;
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

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, VerificationEmailService verificationEmailService, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder =passwordEncoder;
        this.verificationEmailService = verificationEmailService;
        this.jwtService = jwtService;
    }

    public void register(RegisterRequest request){
        if(userRepository.existsByEmail(request.email())){
            throw  new ResponseStatusException(HttpStatus.CONFLICT,"Этот email уже зарегистрирован");
        }
        if(request.password().getBytes(StandardCharsets.UTF_8).length > 72){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Пароль должен занимать не больше 72 байт в UTF-8");
        }
        String passwordHash = passwordEncoder.encode(request.password());
        User user = new User(request.name(),request.email(),passwordHash,request.role().toLowerCase(Locale.ROOT));
        byte[] randomBytes = new byte[32];

        SECURE_RANDOM.nextBytes(randomBytes);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        Instant expiresAt = Instant.now().plus(Duration.ofHours(24));
        user.setEmailVerificationToken(hashToken(token), expiresAt);

        userRepository.save(user);
        String verificationUrl = "https://ваш-сайт.com/verify-email?token=" + token;
        verificationEmailService.sendVerificationEmail(request.email(), verificationUrl);

    }
    public String  login(LoginRequest request){
        User user = userRepository.findByEmail(request.email()).orElseThrow(()-> new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Неверный email или пароль"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Неверный email или пароль");
        }
        if (!user.isEmailVerified()){
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Подтвердите ваш email");
        }
        return jwtService.issueToken(user.getId().toString());
    }
}
