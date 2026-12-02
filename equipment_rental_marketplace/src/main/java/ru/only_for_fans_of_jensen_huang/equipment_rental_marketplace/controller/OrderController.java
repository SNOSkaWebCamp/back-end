package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.CreateOrderRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.OrderResponse;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.UpdateOrderStatusRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service.OrderService;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.MyOrderResponse;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse createOrder(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateOrderRequest request
    ) {
        return orderService.createOrder(jwt.getSubject(), request);
    }
    @GetMapping("/my")
    public List<MyOrderResponse> getMyOrders(@AuthenticationPrincipal Jwt jwt) {
        return orderService.getMyOrders(jwt.getSubject());
    }
    @PatchMapping("/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateOrderStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") UUID id,
            @Valid @RequestBody UpdateOrderStatusRequest request
    ) {
        orderService.updateOrderStatus(jwt.getSubject(), id, request);
    }
}