
package com.order_processing_system.controller;

import com.order_processing_system.dto.OrderRequest;
import com.order_processing_system.dto.OrderResponse;
import com.order_processing_system.dto.PaymentRequest;

import com.order_processing_system.entity.OrderStatus;
import com.order_processing_system.service.OrderService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    // 1. Create Order
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse createOrder(
            @Valid @RequestBody OrderRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {

        return orderService.createOrder(request, idempotencyKey);
    }

    // 2. Get Order By ID
    @GetMapping("/{id}")
    public OrderResponse getOrderById(@PathVariable Long id) {
        return orderService.getOrderById(id);
    }

    // 3. Get All Orders with Pagination, Sorting and Filtering
    @GetMapping
    public ResponseEntity<Page<OrderResponse>> getAllOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "asc") String direction,
            @RequestParam(required = false) OrderStatus status) {

        Page<OrderResponse> orders = orderService.getAllOrders(
                page, size, sortBy, direction, status
        );

        return ResponseEntity.ok(orders);
    }

    // 4. Process Payment
    @PostMapping("/{id}/payment")
    public OrderResponse processPayment(
            @PathVariable Long id,
            @Valid @RequestBody PaymentRequest request) {

        return orderService.processPayment(id, request);
    }

    // 5. Cancel Order
    @PostMapping("/{id}/cancel")
    public OrderResponse cancelOrder(@PathVariable Long id) {
        return orderService.cancelOrder(id);
    }
}
