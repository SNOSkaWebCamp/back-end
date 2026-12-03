package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

public record CreateEquipmentRequest(
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 255) String description,
        @NotNull @Positive @DecimalMax(value = "1000000000", message = "Цена за сутки не должна превышать 1 000 000 000 ₽") BigDecimal pricePerDay,
        @NotBlank @Size(max = 255) String category,
        @NotNull MultipartFile image,
        List<MultipartFile> additionalPhotos
) {
}
