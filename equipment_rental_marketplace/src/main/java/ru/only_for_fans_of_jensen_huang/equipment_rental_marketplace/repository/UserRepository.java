package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.User;

import java.time.Instant;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String Email);

    Optional<User> findByEmail(String Email);


    boolean existsByVerificationTokenHashAndVerificationTokenExpiresAtAfterAndEmailVerifiedFalse(
            String tokenHash, Instant now);

    @Modifying
    @Query(value = """
            UPDATE users
            SET is_email_verified = true,
                password_hash = :passwordHash,
                verification_token = NULL,
                verification_token_expires_at = NULL
            WHERE verification_token = :tokenHash
              AND verification_token_expires_at > :now
              AND is_email_verified = false
            """, nativeQuery = true)
    int confirmEmail(
            @Param("tokenHash") String tokenHash,
            @Param("now") Instant now,
            @Param("passwordHash") String passwordHash
    );

    @Transactional
    @Modifying
    @Query(value = """
            UPDATE users
            SET verification_token = :tokenHash,
                verification_token_expires_at = :expiresAt
            WHERE email = :email
              AND is_email_verified = false
            """, nativeQuery = true)
    int replaceVerificationToken(
            @Param("email") String email,
            @Param("tokenHash") String tokenHash,
            @Param("expiresAt") Instant expiresAt
    );

}