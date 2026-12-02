package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.CreateOrderRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.MyOrderResponse;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.OrderResponse;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.Equipment;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.Order;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.OrderStatus;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.User;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.OrderRepository;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.MyOrderResponse;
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
    @Transactional
    public void approveOrder(String subject, UUID orderId) {
        User owner = authService.requireUser(subject);
        if (!"owner".equals(owner.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Одобрять заявки может только владелец");
        }

        Order order = orderRepository.findOneById(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Заявка не найдена"));

        if (!owner.getId().equals(order.getEquipment().getOwner().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Заявка относится к чужому оборудованию");
        }

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Одобрить можно только ожидающую заявку");
        }

        Equipment equipment = equipmentService.requireActiveEquipmentForUpdate(
                order.getEquipment().getId());

        equipmentService.ensureBookingAvailable(
                equipment.getId(), order.getStartDate(), order.getEndDate());

        order.setStatus(OrderStatus.AWAITING_DEPOSIT);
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
                            order.getCreatedAt());
                })
                .toList();
    }

}