package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.RegisterRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.User;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.UserRepository;

import javax.crypto.spec.SecretKeySpec;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthServiceTests {

    private final UserRepository repository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final VerificationEmailService emailService = mock(VerificationEmailService.class);
    private final AuthService authService =
            new AuthService(repository, passwordEncoder, emailService, mock(JwtService.class),
                    new SecretKeySpec(new byte[32], "HmacSHA256"));
    private final RegisterRequest request =
            new RegisterRequest("Test User", "Test@Example.com", "StrongPass1!", "RENTER");

    @Test
    void duplicateDetectedOnInsertAllowsRollbackWithoutSendingEmail() {
        var failure = rejectInsert("users_email_uq");

        var error = assertThrows(AuthService.DuplicateRegistrationException.class, () -> authService.register(request));
        assertThat(error).hasCause(failure);
        verifyNoInteractions(emailService);
    }

    @Test
    void otherConstraintViolationIsNotReportedAsDuplicateEmail() {
        var failure = rejectInsert("users_verification_token_uq");

        var error = assertThrows(DataIntegrityViolationException.class, () -> authService.register(request));

        assertThat(error).isSameAs(failure);
        verifyNoInteractions(emailService);
    }

    private DataIntegrityViolationException rejectInsert(String constraint) {
        var failure = new DataIntegrityViolationException("Could not save user",
                new ConstraintViolationException("Unique index violation",
                        new SQLException("Unique index violation", "23505"), constraint));
        when(passwordEncoder.encode(request.password())).thenReturn("encoded-password");
        when(repository.saveAndFlush(any(User.class))).thenThrow(failure);
        return failure;
    }
}
