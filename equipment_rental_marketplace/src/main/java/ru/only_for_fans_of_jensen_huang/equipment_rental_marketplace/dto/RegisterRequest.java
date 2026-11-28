package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(max=255) String name,
        @NotBlank @Email @Size(max=255) String email,
        @NotBlank @Size(min=8)
        @Pattern(
                regexp = "(?U)^(?=.*\\p{Lu})(?=.*\\p{Ll})(?=.*\\p{Nd})(?=.*[\\p{P}\\p{S}])\\S+$",
                message = "Пароль должен содержать заглавную и строчную буквы, цифру и спецсимвол, без пробелов"
        ) String password,
        @NotBlank @Pattern(regexp = "RENTER|OWNER") String role
)
{

}
