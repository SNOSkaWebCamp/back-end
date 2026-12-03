package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.CreateEquipmentRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.EquipmentDetailsResponse;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.EquipmentResponse;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.UnavailableDateRange;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.UpdateEquipmentRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.EquipmentCategory;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service.EquipmentService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/equipment")
public class EquipmentController {
    private final EquipmentService equipmentService;
    public EquipmentController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public EquipmentResponse createEquipment(
            @RequestParam("title") String title,
            @RequestParam("description") String description,
            @RequestParam("pricePerDay") BigDecimal pricePerDay,
            @RequestParam("category") String category,
            @RequestParam("image") MultipartFile image,
            @RequestParam(name = "additionalPhotos", required = false) List<MultipartFile> additionalPhotos
    ) {
        return equipmentService.createEquipment(new CreateEquipmentRequest(
                title, description, pricePerDay, category, image, photosOrEmpty(additionalPhotos)));
    }

    @GetMapping
    public List<EquipmentResponse> getEquipmentCatalog(
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "category", required = false) EquipmentCategory category,
            @RequestParam(name = "minPrice", required = false) BigDecimal minPrice,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "startDate", required = false) String startDate,
            @RequestParam(name = "endDate", required = false) String endDate,
            @RequestParam(name = "sort", defaultValue = "newest") String sort
    ) {
        Comparator<EquipmentResponse> comparator = switch (sort) {
            case "oldest" -> Comparator.comparing(EquipmentResponse::createdAt);
            case "newest" -> Comparator.comparing(EquipmentResponse::createdAt).reversed();
            case "price_asc" -> Comparator.comparing(EquipmentResponse::pricePerDay);
            case "price_desc" -> Comparator.comparing(EquipmentResponse::pricePerDay).reversed();
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Недопустимая сортировка");
        };
        return equipmentService.getAllEquipment(search, category, minPrice, maxPrice,
                        parseCatalogDate(startDate), parseCatalogDate(endDate))
                .stream()
                .sorted(comparator.thenComparing(EquipmentResponse::id))
                .toList();
    }

    @GetMapping("/my")
    public List<EquipmentResponse> getMyEquipment() {
        return equipmentService.getMyEquipment();
    }
    @GetMapping("/{id}")
    public EquipmentDetailsResponse getEquipmentById(@PathVariable UUID id) {
        return equipmentService.getById(id);
    }

    @PutMapping(path = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public EquipmentResponse updateEquipment(
            @PathVariable UUID id,
            @RequestParam("title") String title,
            @RequestParam("description") String description,
            @RequestParam("pricePerDay") BigDecimal pricePerDay,
            @RequestParam("category") String category,
            @RequestParam(name = "image", required = false) MultipartFile image,
            @RequestParam(name = "additionalPhotos", required = false) List<MultipartFile> additionalPhotos
    ) {
        return equipmentService.updateEquipment(id, new UpdateEquipmentRequest(
                title, description, pricePerDay, category, image, photosOrEmpty(additionalPhotos)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEquipment(@PathVariable UUID id) {
        equipmentService.deleteEquipment(id);
    }

    @GetMapping("/{id}/availability")
    public List<UnavailableDateRange> getAvailability(@PathVariable UUID id) {
        return equipmentService.getUnavailableDates(id);
    }

    private static List<MultipartFile> photosOrEmpty(List<MultipartFile> photos) {
        return photos == null ? List.of() : photos;
    }

    private static LocalDate parseCatalogDate(String value) {
        if (value == null) {
            return null;
        }

        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Укажите дату в формате YYYY-MM-DD");
        }
    }
}
