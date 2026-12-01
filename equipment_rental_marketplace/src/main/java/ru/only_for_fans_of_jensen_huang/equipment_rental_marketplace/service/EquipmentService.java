package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.validation.Validator;
import org.springframework.web.server.ResponseStatusException;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.CreateEquipmentRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.EquipmentDetailsResponse;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.EquipmentResponse;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.Equipment;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.EquipmentCategory;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.EquipmentStatus;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.User;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.EquipmentRepository;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.UserRepository;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.UUID;

@Service
public class EquipmentService {
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final Validator validator;


    public EquipmentService(EquipmentRepository equipmentRepository, UserRepository userRepository,
                            Validator validator) {
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.validator = validator;
    }

    @Transactional
    public EquipmentResponse createEquipment(CreateEquipmentRequest request) {
        User owner = currentOwner();

        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Укажите данные оборудования");
        }

        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            var violation = violations.iterator().next();
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    violation.getPropertyPath() + " " + violation.getMessage());
        }
        EquipmentCategory category;
        try {
            category = EquipmentCategory.valueOf(request.category());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Недопустимая категория оборудования");
        }

        if (!isPhotoUrl(request.imageUrl())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Ссылка на фото должна быть URL с http:// или https://");
        }


        Equipment equipment = new Equipment(
                owner, request.title(), request.description(),
                request.pricePerDay(), category.name(), request.imageUrl());
        return toResponse(equipmentRepository.save(equipment));
    }


    @Transactional(readOnly = true)
    public List<EquipmentResponse> getAllEquipment(
            String search, EquipmentCategory category,
            BigDecimal minPrice, BigDecimal maxPrice
    ) {
        if ((minPrice != null && minPrice.signum() < 0)
                || (maxPrice != null && maxPrice.signum() < 0)
                || (minPrice != null && maxPrice != null
                && minPrice.compareTo(maxPrice) > 0)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Некорректный диапазон цены");
        }

        return equipmentRepository.findCatalog(
                        EquipmentStatus.ACTIVE,
                        search == null ? "" : search.strip(),
                        category == null ? null : category.name(),
                        minPrice,
                        maxPrice)
                .stream()
                .map(EquipmentService::toResponse)
                .toList();
    }

    private User currentOwner() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwt)
                || !jwt.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Требуется авторизация");
        }

        long userId;
        try {
            userId = Long.parseLong(jwt.getToken().getSubject());
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Некорректный идентификатор пользователя");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Пользователь не найден"));

        if (!"owner".equals(user.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Добавлять оборудование может только владелец");
        }

        return user;
    }

    private static EquipmentResponse toResponse(Equipment equipment) {
        return new EquipmentResponse(
                equipment.getId(),
                equipment.getOwner().getId(),
                equipment.getTitle(),
                equipment.getDescription(),
                equipment.getPricePerDay(),
                equipment.getCategory(),
                equipment.getImageUrl(),
                equipment.getStatus().name(),
                equipment.getCreatedAt()
        );
    }

    private static boolean isPhotoUrl(String value) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();

            return uri.getHost() != null
                    && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme));
        } catch (URISyntaxException ex) {
            return false;
        }
    }

    @Transactional(readOnly = true)
    public List<EquipmentResponse> getMyEquipment() {
        Long ownerId = currentOwner().getId();

        return equipmentRepository.findAllByOwner_Id(ownerId).stream()
                .map(EquipmentService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public EquipmentDetailsResponse getById(UUID id) {
        Equipment equipment = equipmentRepository.findById(id)
                .filter(item -> item.getStatus() == EquipmentStatus.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Оборудование не найдено"));

        User owner = equipment.getOwner();
        return new EquipmentDetailsResponse(
                equipment.getId(),
                equipment.getTitle(),
                equipment.getDescription(),
                equipment.getPricePerDay(),
                equipment.getCategory(),
                equipment.getImageUrl(),
                new EquipmentDetailsResponse.PublicOwner(owner.getId(), owner.getName())
        );
    }
}
