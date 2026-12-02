package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.Order;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.OrderStatus;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {
    boolean existsByEquipment_IdAndStatus(UUID equipmentId, OrderStatus status);


    List<Order> findAllByEquipment_IdAndStatusInOrderByStartDateAscEndDateAsc(
            UUID equipmentId, Collection<OrderStatus> statuses
    );
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findOneById(UUID id);
    @Query("""
        select distinct o.equipment.id
        from Order o
        where o.equipment.id in :equipmentIds
          and o.status in :statuses
          and o.startDate < o.endDate
          and o.startDate < :endDate
          and o.endDate > :startDate
        """)
    List<UUID> findBusyEquipmentIds(
            @Param("equipmentIds") Collection<UUID> equipmentIds,
            @Param("statuses") Collection<OrderStatus> statuses,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
    @EntityGraph(attributePaths = {"equipment", "equipment.owner"})
    List<Order> findAllByRenter_IdOrderByCreatedAtDescIdDesc(Long renterId);

    @EntityGraph(attributePaths = {"equipment", "renter"})
    List<Order> findAllByEquipment_Owner_IdOrderByCreatedAtDescIdDesc(Long ownerId);
}
