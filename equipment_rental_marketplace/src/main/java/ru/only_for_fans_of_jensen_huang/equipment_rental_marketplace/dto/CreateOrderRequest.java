package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record CreateOrderRequest(
        @NotNull UUID equipmentId,
        @NotNull @FutureOrPresent LocalDate startDate,
        @NotNull LocalDate endDate
) {
}