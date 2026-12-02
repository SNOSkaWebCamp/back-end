package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;

import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record MyOrderResponse(
        UUID id,
        EquipmentSummary equipment,
        Counterparty counterparty,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal totalPrice,
        OrderStatus status,
        Instant createdAt,
        String reason
) {
    public record EquipmentSummary(UUID id, String title, String imageUrl) {
    }

    public record Counterparty(Long id, String name) {
    }
}