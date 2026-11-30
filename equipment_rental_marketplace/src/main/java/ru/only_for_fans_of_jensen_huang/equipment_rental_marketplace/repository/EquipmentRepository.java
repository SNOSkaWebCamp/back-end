package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.Equipment;

import java.util.UUID;

public interface EquipmentRepository extends JpaRepository<Equipment, UUID> {
}
