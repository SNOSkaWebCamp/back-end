package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.CreateOrderRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.OrderResponse;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service.OrderService;
import org.springframework.web.bind.annotation.GetMapping;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.MyOrderResponse;
import java.util.List;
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
}