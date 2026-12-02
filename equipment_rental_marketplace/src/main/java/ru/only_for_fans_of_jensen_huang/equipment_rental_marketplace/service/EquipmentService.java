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
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.UnavailableDateRange;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.*;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.EquipmentRepository;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.OrderRepository;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.UserRepository;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class EquipmentService {
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final Validator validator;
    private static final Set<OrderStatus> BLOCKING_ORDER_STATUSES = Set.of(
            OrderStatus.AWAITING_DEPOSIT,
            OrderStatus.IN_RENT,
            OrderStatus.DISPUTED
    );

    private final OrderRepository orderRepository;

    public EquipmentService(EquipmentRepository equipmentRepository,
                            UserRepository userRepository,
                            Validator validator,
                            OrderRepository orderRepository) {
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.validator = validator;
        this.orderRepository = orderRepository;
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
            BigDecimal minPrice, BigDecimal maxPrice,
            LocalDate startDate, LocalDate endDate
    ) {
        if ((minPrice != null && minPrice.signum() < 0)
                || (maxPrice != null && maxPrice.signum() < 0)
                || (minPrice != null && maxPrice != null
                && minPrice.compareTo(maxPrice) > 0)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Некорректный диапазон цены");
        }

        if (startDate != null || endDate != null) {
            validateRentalDates(startDate, endDate);
        }

        List<Equipment> equipment = equipmentRepository.findCatalog(
                EquipmentStatus.ACTIVE,
                search == null ? "" : search.strip(),
                category == null ? null : category.name(),
                minPrice, maxPrice);

        Set<UUID> busyIds = Set.of();
        if (startDate != null && !equipment.isEmpty()) {
            List<UUID> equipmentIds = equipment.stream()
                    .map(Equipment::getId)
                    .toList();
            busyIds = Set.copyOf(orderRepository.findBusyEquipmentIds(
                    equipmentIds, BLOCKING_ORDER_STATUSES, startDate, endDate));
        }

        Set<UUID> excludedIds = busyIds;
        return equipment.stream()
                .filter(item -> !excludedIds.contains(item.getId()))
                .map(EquipmentService::toResponse)
                .toList();
    }

    private static void validateRentalDates(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Передайте обе даты аренды");
        }

        if (!startDate.isBefore(endDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Дата возврата должна быть позже даты начала");
        }
    }

    @Transactional(readOnly = true)
    public void ensureBookingAvailable(UUID equipmentId, LocalDate startDate, LocalDate endDate) {
        validateRentalDates(startDate, endDate);

        if (startDate.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Дата начала аренды уже прошла");
        }

        if (!orderRepository.findBusyEquipmentIds(
                List.of(equipmentId), BLOCKING_ORDER_STATUSES, startDate, endDate).isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Оборудование занято в выбранный период");
        }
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
        Equipment equipment = requireActiveEquipment(id);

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

    @Transactional(readOnly = true)
    public List<UnavailableDateRange> getUnavailableDates(UUID equipmentId) {
        requireActiveEquipment(equipmentId);

        return orderRepository
                .findAllByEquipment_IdAndStatusInOrderByStartDateAscEndDateAsc(
                        equipmentId, BLOCKING_ORDER_STATUSES)
                .stream()
                .map(order -> new UnavailableDateRange(
                        order.getStartDate(), order.getEndDate()))
                .toList();
    }

   Equipment requireActiveEquipment(UUID id) {
        return equipmentRepository.findById(id)
                .filter(item -> item.getStatus() == EquipmentStatus.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Оборудование не найдено"));
    }

    Equipment requireActiveEquipmentForUpdate(UUID id) {
        return equipmentRepository.findByIdAndStatus(id, EquipmentStatus.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Оборудование не найдено"));
    }

}
