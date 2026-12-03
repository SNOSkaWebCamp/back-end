package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service.EquipmentRatingService;

import java.math.BigDecimal;
import java.util.UUID;

@RestController
@RequestMapping("/api/equipment/{id}/rating")
public class EquipmentRatingController {
    private final EquipmentRatingService service;

    public EquipmentRatingController(EquipmentRatingService service) {
        this.service = service;
    }

    public record Request(@NotNull @Min(1) @Max(5) @Digits(integer = 1, fraction = 0) BigDecimal score) {}

    @GetMapping
    public EquipmentRatingService.Rating get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.get(id, jwt.getSubject());
    }

    @PutMapping
    public EquipmentRatingService.Rating put(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                             @Valid @RequestBody Request request) {
        return service.rate(id, jwt.getSubject(), request.score().intValueExact());
    }
}
