package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
        @Schema(description = "JWT для запросов к защищённым эндпоинтам. Действует 15 минут.")
        String accessToken
) {}
