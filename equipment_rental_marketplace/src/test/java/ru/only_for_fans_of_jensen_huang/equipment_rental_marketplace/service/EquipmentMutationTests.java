package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.CreateEquipmentRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.UpdateEquipmentRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.*;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class EquipmentMutationTests {
    @AutoClose
    private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

    private final EquipmentRepository equipmentRepository = mock(EquipmentRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final EquipmentPhotoStorage photos = mock(EquipmentPhotoStorage.class);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final EquipmentService service = new EquipmentService(equipmentRepository, userRepository,
            VALIDATORS.getValidator(), photos, orders);
    private final UUID id = UUID.randomUUID();
    private final User owner = mock(User.class);
    private final Equipment equipment = new Equipment(owner, "Old", "Old description",
            BigDecimal.ONE, "OTHER", "/old.jpg");

    @AfterEach void clearAuthentication() { SecurityContextHolder.clearContext(); }

    private void authenticate(String role) {
        when(owner.getId()).thenReturn(1L);
        when(owner.getRole()).thenReturn(role);
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        var jwt = Jwt.withTokenValue("token").header("alg", "none").subject("1").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
        when(equipmentRepository.findByIdAndStatus(id, EquipmentStatus.ACTIVE)).thenReturn(Optional.of(equipment));
    }

    private UpdateEquipmentRequest request(MultipartFile image, MultipartFile... additionalPhotos) {
        return new UpdateEquipmentRequest("New", "New description", BigDecimal.TEN,
                "LIGHTING", image, List.of(additionalPhotos));
    }

    private void expectStatus(HttpStatus status, Runnable action) {
        assertThat(assertThrows(ResponseStatusException.class, action::run).getStatusCode()).isEqualTo(status);
    }

    @Test void updatesFieldsAndPreservesPhotoWhenOmitted() {
        authenticate("owner");
        var response = service.updateEquipment(id, request(null));
        assertThat(equipment.getTitle()).isEqualTo("New");
        assertThat(equipment.getDescription()).isEqualTo("New description");
        assertThat(equipment.getPricePerDay()).isEqualByComparingTo(BigDecimal.TEN);
        assertThat(equipment.getCategory()).isEqualTo("LIGHTING");
        assertThat(response.imageUrl()).isEqualTo("/old.jpg");
        verifyNoInteractions(photos);
    }

    @Test void creationAndUpdateEnforceMaximumDailyPrice() {
        authenticate("owner");
        var image = new MockMultipartFile("image", "equipment.jpg", "image/jpeg", new byte[]{1});
        var aboveLimit = new BigDecimal("1000000000.01");
        expectStatus(HttpStatus.BAD_REQUEST, () -> service.createEquipment(
                new CreateEquipmentRequest("Title", "Description", aboveLimit, "OTHER", image, List.of())));
        expectStatus(HttpStatus.BAD_REQUEST, () -> service.updateEquipment(id,
                new UpdateEquipmentRequest("Title", "Description", aboveLimit, "OTHER", image, List.of())));
        assertThat(equipment.getPricePerDay()).isEqualByComparingTo(BigDecimal.ONE);
        verifyNoInteractions(photos);
        verify(equipmentRepository, never()).save(any());

        var limit = new BigDecimal("1000000000");
        when(photos.save(image)).thenReturn("/new.jpg");
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        assertThat(service.createEquipment(
                new CreateEquipmentRequest("Title", "Description", limit, "OTHER", image, List.of())).pricePerDay())
                .isEqualByComparingTo(limit);
        assertThat(service.updateEquipment(id,
                new UpdateEquipmentRequest("Title", "Description", limit, "OTHER", null, List.of())).pricePerDay())
                .isEqualByComparingTo(limit);
    }

    @Test void replacesPhotoWhenSupplied() {
        authenticate("owner");
        var image = new MockMultipartFile("image", "new.jpg", "image/jpeg", new byte[]{1});
        when(photos.save(image)).thenReturn("/new.jpg");
        assertThat(service.updateEquipment(id, request(image)).imageUrl()).isEqualTo("/new.jpg");
    }

    @Test void appendsPhotosInOrderAndEnforcesTotalLimitBeforeSaving() {
        authenticate("owner");
        equipment.getAdditionalPhotoUrls().addAll(List.of("/1.png", "/2.png", "/3.png"));
        var front = new MockMultipartFile("additionalPhotos", new byte[]{1});
        var side = new MockMultipartFile("additionalPhotos", new byte[]{2});
        when(photos.save(front)).thenReturn("/front.png");
        when(photos.save(side)).thenReturn("/side.png");

        var response = service.updateEquipment(id, request(null, front, side));
        assertThat(response.imageUrl()).isEqualTo("/old.jpg");
        assertThat(response.additionalPhotoUrls())
                .containsExactly("/1.png", "/2.png", "/3.png", "/front.png", "/side.png");

        var extra = new MockMultipartFile("additionalPhotos", new byte[]{3});
        expectStatus(HttpStatus.BAD_REQUEST, () -> service.updateEquipment(id, request(front, extra)));
        verify(photos, never()).save(extra);
        verify(photos).save(front);
    }

    @Test void deleteDeactivatesEquipment() {
        authenticate("owner");
        service.deleteEquipment(id);
        assertThat(equipment.getStatus()).isEqualTo(EquipmentStatus.INACTIVE);
        verify(equipmentRepository, never()).delete(any());
    }

    @Test void pendingOrderPreventsDeletion() {
        authenticate("owner");
        when(orders.existsByEquipment_IdAndStatus(id, OrderStatus.PENDING)).thenReturn(true);
        expectStatus(HttpStatus.CONFLICT, () -> service.deleteEquipment(id));
        assertThat(equipment.getStatus()).isEqualTo(EquipmentStatus.ACTIVE);
    }

    @Test void mutationsRequireAuthentication() {
        expectStatus(HttpStatus.UNAUTHORIZED, () -> service.updateEquipment(id, request(null)));
        expectStatus(HttpStatus.UNAUTHORIZED, () -> service.deleteEquipment(id));
    }

    @Test void renterCannotMutateEquipment() {
        authenticate("renter");
        expectStatus(HttpStatus.FORBIDDEN, () -> service.updateEquipment(id, request(null)));
        expectStatus(HttpStatus.FORBIDDEN, () -> service.deleteEquipment(id));
    }

    @Test void anotherOwnerCannotMutateEquipment() {
        authenticate("owner");
        when(owner.getId()).thenReturn(2L);
        var caller = mock(User.class);
        when(caller.getId()).thenReturn(1L);
        when(caller.getRole()).thenReturn("owner");
        when(userRepository.findById(1L)).thenReturn(Optional.of(caller));
        expectStatus(HttpStatus.FORBIDDEN, () -> service.updateEquipment(id, request(null)));
        expectStatus(HttpStatus.FORBIDDEN, () -> service.deleteEquipment(id));
        assertThat(equipment.getTitle()).isEqualTo("Old");
        assertThat(equipment.getStatus()).isEqualTo(EquipmentStatus.ACTIVE);
    }

    @Test void missingOrInactiveEquipmentReturnsNotFound() {
        authenticate("owner");
        when(equipmentRepository.findByIdAndStatus(id, EquipmentStatus.ACTIVE)).thenReturn(Optional.empty());
        expectStatus(HttpStatus.NOT_FOUND, () -> service.updateEquipment(id, request(null)));
        expectStatus(HttpStatus.NOT_FOUND, () -> service.deleteEquipment(id));
    }

    @Test void invalidUpdatesDoNotChangeEquipmentOrStorePhotos() {
        authenticate("owner");
        for (var invalid : List.of(
                new UpdateEquipmentRequest("", "Description", BigDecimal.TEN, "OTHER", null, List.of()),
                new UpdateEquipmentRequest("Title", "", BigDecimal.TEN, "OTHER", null, List.of()),
                new UpdateEquipmentRequest("Title", "Description", BigDecimal.ZERO, "OTHER", null, List.of()),
                new UpdateEquipmentRequest("Title", "Description", BigDecimal.TEN, "UNKNOWN", null, List.of()))) {
            expectStatus(HttpStatus.BAD_REQUEST, () -> service.updateEquipment(id, invalid));
        }
        assertThat(equipment.getTitle()).isEqualTo("Old");
        verifyNoInteractions(photos);
    }
}
