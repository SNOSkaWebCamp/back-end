package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;
import io.swagger.v3.oas.annotations.media.Schema;

public record MeResponse(
        @Schema(description = "Идентификатор пользователя.", example = "42")
        Long id,
        @Schema(description = "Имя пользователя.", example = "Анна")
        String name,
        @Schema(description = "Адрес электронной почты.", example = "anna@example.com")
        String email,
        @Schema(description = "Роль пользователя. renter — арендатор, owner — владелец.",
                allowableValues = {"renter", "owner"}, example = "renter")
        String role,
        @Schema(description = "Подтверждён ли адрес электронной почты.", example = "true")
        boolean emailVerified) {
}
