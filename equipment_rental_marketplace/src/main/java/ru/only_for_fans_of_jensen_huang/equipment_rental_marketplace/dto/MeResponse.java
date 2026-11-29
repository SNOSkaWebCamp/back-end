package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;



public record MeResponse(

        Long id,
        String name,
        String email,
        String role,
        boolean emailVerified) {
}
