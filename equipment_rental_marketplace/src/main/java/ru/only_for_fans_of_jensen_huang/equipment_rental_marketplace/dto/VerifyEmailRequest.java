package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record VerifyEmailRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @Schema(description = "Восьмизначный одноразовый код из письма.")
        @NotBlank @Pattern(regexp = "[0-9]{8}") String code,
        @Schema(description = "Пароль для входа после подтверждения.", format = "password")
        @NotBlank @Size(min = 8, max = 72)
        @Pattern(regexp = RegisterRequest.PASSWORD_PATTERN) String password
) {}
