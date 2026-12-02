package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnTransformer;

import java.time.Instant;

@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "users")
public class User {
    @Id
    @Getter
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private  Long id;
    @Getter
    @Column(nullable = false)
    private String name;
    @Getter
    @Column(nullable = false)
    private String email;

    @Getter
    @Column(nullable = false, name ="password_hash")
    private String passwordHash;
    @Getter
    @Column(nullable = false, columnDefinition = "users_role")
    @ColumnTransformer(read = "cast(role as text)", write = "cast(? as users_role)")
    private String role;

    // JPA persists both fields. The repository reads them from SQL.
    @SuppressWarnings({"unused", "FieldCanBeLocal"})
    @Column(name = "verification_token")
    private String verificationTokenHash;

    @SuppressWarnings({"unused", "FieldCanBeLocal"})
    @Column(name = "verification_token_expires_at")
    private Instant verificationTokenExpiresAt;

    public User(String name, String email, String passwordHash, String role) {
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public void setEmailVerificationToken(String tokenHash, Instant expiresAt) {
        this.verificationTokenHash = tokenHash;
        this.verificationTokenExpiresAt = expiresAt;
    }

    @Getter
    @Column(name = "is_email_verified", nullable = false)
    private boolean emailVerified;


}
