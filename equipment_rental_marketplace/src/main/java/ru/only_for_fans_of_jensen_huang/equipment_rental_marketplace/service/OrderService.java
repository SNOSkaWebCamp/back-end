package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.CreateOrderRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.OrderResponse;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.Equipment;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.Order;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.User;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.OrderRepository;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;

@Service
public class OrderService {

    private final AuthService authService;
    private final EquipmentService equipmentService;
    private final OrderRepository orderRepository;

    public OrderService(AuthService authService,
                        EquipmentService equipmentService,
                        OrderRepository orderRepository) {
        this.authService = authService;
        this.equipmentService = equipmentService;
        this.orderRepository = orderRepository;
    }

    @Transactional
    public OrderResponse createOrder(String subject, CreateOrderRequest request) {
        User renter = authService.requireUser(subject);
        if (!"renter".equals(renter.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Создавать заявки может только арендатор");
        }

        Equipment equipment = equipmentService.requireActiveEquipment(request.equipmentId());
        if (renter.getId().equals(equipment.getOwner().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Нельзя арендовать своё оборудование");
        }

        equipmentService.ensureBookingAvailable(
                equipment.getId(), request.startDate(), request.endDate());

        long rentalDays = ChronoUnit.DAYS.between(request.startDate(), request.endDate());
        BigDecimal totalPrice = equipment.getPricePerDay()
                .multiply(BigDecimal.valueOf(rentalDays));

        Order order = orderRepository.save(new Order(
                equipment, renter, request.startDate(), request.endDate(), totalPrice));

        return new OrderResponse(
                order.getId(),
                equipment.getId(),
                renter.getId(),
                order.getStartDate(),
                order.getEndDate(),
                order.getTotalPrice(),
                order.getStatus(),
                order.getCreatedAt(),
                order.getUpdatedAt());
    }
}