package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.Validator;
import org.springframework.web.server.ResponseStatusException;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.CreateEquipmentRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.EquipmentDetailsResponse;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.EquipmentResponse;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.UnavailableDateRange;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.UpdateEquipmentRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.*;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.EquipmentRepository;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.OrderRepository;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.UserRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class EquipmentService {
    private static final int MAX_ADDITIONAL_PHOTOS = 5;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final Validator validator;
    private final EquipmentPhotoStorage photoStorage;
    private static final Set<OrderStatus> BLOCKING_ORDER_STATUSES = Set.of(
            OrderStatus.AWAITING_DEPOSIT,
            OrderStatus.IN_RENT,
            OrderStatus.DISPUTED
    );

    private final OrderRepository orderRepository;

    public EquipmentService(EquipmentRepository equipmentRepository,
                            UserRepository userRepository,
                            Validator validator, EquipmentPhotoStorage photoStorage,
                            OrderRepository orderRepository) {
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.validator = validator;
        this.photoStorage = photoStorage;
        this.orderRepository = orderRepository;
    }

    @Transactional
    public EquipmentResponse createEquipment(CreateEquipmentRequest request) {
        User owner = currentOwner();
        validateEquipmentRequest(request);
        EquipmentCategory category = parseCategory(request.category());

        validatePhotoCount(0, request.additionalPhotos());
        String imageUrl = photoStorage.save(request.image());
        Equipment equipment = new Equipment(
                owner, request.title(), request.description(),
                request.pricePerDay(), category.name(), imageUrl);
        addPhotos(equipment, request.additionalPhotos());

        return toResponse(equipmentRepository.save(equipment));
    }

    @Transactional
    public EquipmentResponse updateEquipment(UUID id, UpdateEquipmentRequest request) {
        Equipment equipment = requireOwnedEquipmentForUpdate(id);
        validateEquipmentRequest(request);
        EquipmentCategory category = parseCategory(request.category());

        validatePhotoCount(equipment.getAdditionalPhotoUrls().size(), request.additionalPhotos());
        String imageUrl = equipment.getImageUrl();
        if (request.image() != null) {
            String replacement = photoStorage.save(request.image());
            photoStorage.discardAfterCommit(imageUrl);
            imageUrl = replacement;
        }
        equipment.updateDetails(request.title(), request.description(),
                request.pricePerDay(), category.name(), imageUrl);
        addPhotos(equipment, request.additionalPhotos());
        return toResponse(equipment);
    }

    private static void validatePhotoCount(int existing, List<MultipartFile> photos) {
        if (existing + photos.size() > MAX_ADDITIONAL_PHOTOS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Можно добавить не более пяти дополнительных фотографий");
        }
    }

    private void addPhotos(Equipment equipment, List<MultipartFile> photos) {
        for (MultipartFile photo : photos) {
            equipment.getAdditionalPhotoUrls().add(photoStorage.save(photo));
        }
    }

    @Transactional
    public void deleteEquipment(UUID id) {
        Equipment equipment = requireOwnedEquipmentForUpdate(id);
        if (orderRepository.existsByEquipment_IdAndStatus(id, OrderStatus.PENDING)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Сначала обработайте ожидающие заявки на оборудование");
        }
        equipment.deactivate();
    }

    private Equipment requireOwnedEquipmentForUpdate(UUID id) {
        Long ownerId = currentOwner().getId();
        Equipment equipment = requireActiveEquipmentForUpdate(id);
        if (!ownerId.equals(equipment.getOwner().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Оборудование принадлежит другому владельцу");
        }
        return equipment;
    }

    private void validateEquipmentRequest(Object request) {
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
    }

    private static EquipmentCategory parseCategory(String category) {
        try {
            return EquipmentCategory.valueOf(category);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Недопустимая категория оборудования");
        }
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

        User user = userRepository.findById(parseUserId(jwt))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Пользователь не найден"));

        if (!"owner".equals(user.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Действие доступно только владельцу оборудования");
        }

        return user;
    }

    private static long parseUserId(JwtAuthenticationToken jwt) {
        try {
            return Long.parseLong(Objects.toString(jwt.getToken().getSubject(), ""));
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Некорректный идентификатор пользователя");
        }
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
                List.copyOf(equipment.getAdditionalPhotoUrls()),
                equipment.getStatus().name(),
                equipment.getCreatedAt(),
                equipment.getRatingAverage(), equipment.getRatingCount()
        );
    }



    @Transactional(readOnly = true)
    public List<EquipmentResponse> getMyEquipment() {
        Long ownerId = currentOwner().getId();

        return equipmentRepository.findAllByOwner_IdAndStatus(ownerId, EquipmentStatus.ACTIVE).stream()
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
                List.copyOf(equipment.getAdditionalPhotoUrls()),
                new EquipmentDetailsResponse.PublicOwner(owner.getId(), owner.getName()),
                equipment.getRatingAverage(),
                equipment.getRatingCount()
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
