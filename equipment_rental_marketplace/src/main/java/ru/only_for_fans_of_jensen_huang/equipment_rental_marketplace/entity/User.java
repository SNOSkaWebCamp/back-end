package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnTransformer;

@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private  Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false, name ="password_hash")
    private String passwordHash;

    @Column(nullable = false, columnDefinition = "users_role")
    @ColumnTransformer(read = "cast(role as text)", write = "cast(? as users_role)")
    private String role;

    public User(String name, String email, String passwordHash, String role) {
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }


}
