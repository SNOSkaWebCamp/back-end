package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;


import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@SuppressWarnings("unused") // Jackson invokes the record constructor for request bodies.
public record LoginRequest(

        @Schema(description = "Адрес электронной почты, указанный при регистрации.", example = "anna@example.com")
        @NotBlank @Email @Size(max = 255) String email,
        @Schema(description = "Пароль учётной записи.", format = "password")
        @NotBlank String password) {

}
