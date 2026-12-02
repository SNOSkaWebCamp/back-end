package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;

import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        UUID equipmentId,
        String equipmentTitle,
        Long renterId,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal totalPrice,
        OrderStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}