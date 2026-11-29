package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.User;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User,Long> {

    boolean existsByEmail(String Email);
    Optional<User> findByEmail(String Email);

}
