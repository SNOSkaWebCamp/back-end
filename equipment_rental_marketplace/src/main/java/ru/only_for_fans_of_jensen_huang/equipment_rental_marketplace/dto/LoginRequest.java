package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;


import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginRequest(

        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank String password) {

}
