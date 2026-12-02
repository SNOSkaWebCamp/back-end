package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;

import java.time.LocalDate;

public record UnavailableDateRange(LocalDate startDate, LocalDate endDate) {
}
