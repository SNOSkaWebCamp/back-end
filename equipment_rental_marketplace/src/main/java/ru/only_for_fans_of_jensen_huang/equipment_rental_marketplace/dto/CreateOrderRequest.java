package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

@SuppressWarnings("unused") // Jackson invokes the record constructor for request bodies.
public record CreateOrderRequest(
        @NotNull UUID equipmentId,
        @NotNull  LocalDate startDate,
        @NotNull LocalDate endDate
) {
}
