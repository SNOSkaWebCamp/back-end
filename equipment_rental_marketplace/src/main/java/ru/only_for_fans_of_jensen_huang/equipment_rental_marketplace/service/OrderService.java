package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.*;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.Equipment;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.Order;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.OrderStatus;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.User;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.OrderRepository;

import java.util.List;
import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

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

        Equipment equipment = equipmentService.requireActiveEquipmentForUpdate(
                request.equipmentId());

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
                equipment.getTitle(),
                renter.getId(),
                order.getStartDate(),
                order.getEndDate(),
                order.getTotalPrice(),
                order.getStatus(),
                order.getCreatedAt(),
                order.getUpdatedAt());
    }

    @Transactional(readOnly = true)
    public List<MyOrderResponse> getMyOrders(String subject) {
        User user = authService.requireUser(subject);

        List<Order> orders = switch (user.getRole()) {
            case "renter" ->
                    orderRepository.findAllByRenter_IdOrderByCreatedAtDescIdDesc(user.getId());
            case "owner" ->
                    orderRepository.findAllByEquipment_Owner_IdOrderByCreatedAtDescIdDesc(user.getId());
            default -> throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Просмотр заявок недоступен для этой роли");
        };

        boolean renterView = "renter".equals(user.getRole());

        return orders.stream()
                .map(order -> {
                    Equipment equipment = order.getEquipment();
                    User counterparty = renterView ? equipment.getOwner() : order.getRenter();

                    return new MyOrderResponse(
                            order.getId(),
                            new MyOrderResponse.EquipmentSummary(
                                    equipment.getId(), equipment.getTitle(), equipment.getImageUrl()),
                            new MyOrderResponse.Counterparty(
                                    counterparty.getId(), counterparty.getName()),
                            order.getStartDate(),
                            order.getEndDate(),
                            order.getTotalPrice(),
                            order.getStatus(),
                            order.getCreatedAt(),
                            order.getDisputeReason());
                })
                .toList();
    }
    @Transactional
    public void updateOrderStatus(String subject, UUID orderId, UpdateOrderStatusRequest request) {
        User actor = authService.requireUser(subject);
        Order order = orderRepository.findOneById(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Заявка не найдена"));

        OrderStatus current = order.getStatus();
        OrderStatus target = request.status();
        Equipment equipment = order.getEquipment();

        boolean equipmentOwner = "owner".equals(actor.getRole())
                && actor.getId().equals(equipment.getOwner().getId());
        boolean renterOpeningDispute = "renter".equals(actor.getRole())
                && actor.getId().equals(order.getRenter().getId())
                && target == OrderStatus.DISPUTED;

        if (!equipmentOwner && !renterOpeningDispute) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Нет права изменить статус этой заявки");
        }

        boolean allowed = switch (current) {
            case PENDING ->
                    target == OrderStatus.AWAITING_DEPOSIT || target == OrderStatus.REJECTED;
            case AWAITING_DEPOSIT ->
                    target == OrderStatus.IN_RENT || target == OrderStatus.CANCELLED;
            case IN_RENT ->
                    target == OrderStatus.COMPLETED || target == OrderStatus.DISPUTED;
            case REJECTED, CANCELLED, COMPLETED, DISPUTED -> false;
        };

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Недопустимый переход из " + current + " в " + target);
        }

        if (target == OrderStatus.AWAITING_DEPOSIT) {
            equipmentService.requireActiveEquipmentForUpdate(equipment.getId());
            equipmentService.ensureBookingAvailable(
                    equipment.getId(), order.getStartDate(), order.getEndDate());
        }

        if (target == OrderStatus.DISPUTED) {
            String reason = request.reason();
            if (reason == null || reason.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Укажите причину спора");
            }
            order.setDisputeReason(reason.strip());
        }

        order.setStatus(target);
    }

}