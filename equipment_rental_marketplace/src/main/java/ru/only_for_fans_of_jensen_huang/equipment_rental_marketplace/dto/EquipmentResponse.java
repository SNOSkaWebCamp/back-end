package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EquipmentResponse(
        UUID id,
        Long ownerId,
        String title,
        String description,
        BigDecimal pricePerDay,
        String category,
        String imageUrl,
        List<String> additionalPhotoUrls,
        String status,
        Instant createdAt,
        Double ratingAverage,
        long ratingCount
) {}
