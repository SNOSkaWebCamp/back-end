package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.OrderStatus;

public record UpdateOrderStatusRequest(
        @NotNull OrderStatus status,
        @Size(max = 2000) String reason
) {
}