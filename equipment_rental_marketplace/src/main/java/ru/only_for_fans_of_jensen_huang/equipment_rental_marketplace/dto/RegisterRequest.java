package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @Schema(description = "Имя пользователя.", example = "Анна")
        @NotBlank @Size(max=255) String name,
        @Schema(description = "Адрес, на который придёт письмо подтверждения.", example = "anna@example.com")
        @NotBlank @Email @Size(max=255) String email,
        @Schema(description = "От 8 символов и до 72 байт в UTF-8. Нужны заглавная и строчная буквы, цифра и спецсимвол. Пробелы запрещены.",
                format = "password")
        @NotBlank @Size(min=8)
        @Pattern(
                regexp = RegisterRequest.PASSWORD_PATTERN,
                message = "Пароль должен содержать заглавную и строчную буквы, цифру и спецсимвол, без пробелов"
        ) String password,
        @Schema(description = "Роль при регистрации. RENTER — арендатор, OWNER — владелец.",
                allowableValues = {"RENTER", "OWNER"}, example = "RENTER")
        @NotBlank @Pattern(regexp = "RENTER|OWNER") String role
)
{
    public static final String PASSWORD_PATTERN = "(?U)^(?=.*\\p{Lu})(?=.*\\p{Ll})(?=.*\\p{Nd})(?=.*[\\p{P}\\p{S}])\\S+$";
}
