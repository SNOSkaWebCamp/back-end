package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.Order;

import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {
}