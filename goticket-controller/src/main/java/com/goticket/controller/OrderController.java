package com.goticket.controller;

import com.goticket.application.service.OrderService;
import com.goticket.controller.dto.ApiResponse;
import com.goticket.controller.dto.OrderRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<ApiResponse<Map<String, String>>> placeOrder(@Valid @RequestBody OrderRequest request) {
        String orderId = orderService.orderTicket(
                request.userId(),
                request.ticketId(),
                request.quantity() != null ? request.quantity() : 1
        );

        return ResponseEntity.ok(ApiResponse.success(
                "ORDER_PLACED_SUCCESS",
                "Order placed successfully, processing asynchronously",
                Map.of("orderId", orderId)
        ));
    }
}
