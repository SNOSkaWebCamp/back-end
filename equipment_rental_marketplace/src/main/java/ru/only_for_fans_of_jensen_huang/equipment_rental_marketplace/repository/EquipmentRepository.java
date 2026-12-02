package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.Equipment;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.EquipmentStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface EquipmentRepository extends JpaRepository<Equipment, UUID> {
    List<Equipment> findAllByStatus(EquipmentStatus status);
    List<Equipment> findAllByOwner_IdAndStatus(Long ownerId, EquipmentStatus status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Equipment> findByIdAndStatus(UUID id, EquipmentStatus status);
    @Query("""
        select e from Equipment e
        where e.status = :status
          and (:search = '' or locate(lower(:search), lower(e.title)) > 0)
          and e.category = coalesce(:category, e.category)
          and e.pricePerDay >= coalesce(:minPrice, e.pricePerDay)
          and e.pricePerDay <= coalesce(:maxPrice, e.pricePerDay)
        """)
    List<Equipment> findCatalog(
            @Param("status") EquipmentStatus status,
            @Param("search") String search,
            @Param("category") String category,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice
    );

}
