package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record EquipmentDetailsResponse(
        UUID id,
        String title,
        String description,
        BigDecimal pricePerDay,
        String category,
        String imageUrl,
        List<String> additionalPhotoUrls,
        PublicOwner owner,
        Double ratingAverage,
        long ratingCount
) {
    public record PublicOwner(Long id, String name) {}
}
