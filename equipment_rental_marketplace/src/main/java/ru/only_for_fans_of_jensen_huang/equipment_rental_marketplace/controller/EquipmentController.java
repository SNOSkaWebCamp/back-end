package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.CreateEquipmentRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.EquipmentResponse;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.EquipmentCategory;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service.EquipmentService;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/equipment")
public class EquipmentController {
    private final EquipmentService equipmentService;
    public EquipmentController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EquipmentResponse createEquipment(@RequestBody CreateEquipmentRequest request) {
        return equipmentService.createEquipment(request);
    }

    public List<EquipmentResponse> getEquipmentCatalog(
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "category", required = false) EquipmentCategory category,
            @RequestParam(name = "minPrice", required = false) BigDecimal minPrice,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice
    ) {
        return equipmentService.getAllEquipment(search, category, minPrice, maxPrice);
    }
    @GetMapping("/my")
    public List<EquipmentResponse> getMyEquipment() {
        return equipmentService.getMyEquipment();
    }
}
