
package com.order_processing_system.service;

import com.order_processing_system.dto.*;
import com.order_processing_system.entity.*;
import com.order_processing_system.exception.InsufficientStockException;
import com.order_processing_system.repository.OrderRepository;
import com.order_processing_system.repository.ProductRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final IdempotencyService idempotencyService;

    // 1. CREATE ORDER
    @Transactional
    public OrderResponse createOrder(
            OrderRequest request,
            String idempotencyKey) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Idempotency-Key header is required"
            );
        }

        if (idempotencyKey.length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Idempotency-Key must not exceed 100 characters"
            );
        }

        String fingerprint = generateFingerprint(request);

        IdempotencyRecord record =
                idempotencyService.claimKey(idempotencyKey, fingerprint);

        // Same key but different request body
        if (!fingerprint.equals(record.getRequestFingerprint())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Idempotency-Key already used with different order details"
            );
        }

        // Same key and order already exists
        if (record.getOrderId() != null) {

            Order existingOrder = orderRepository
                    .findById(record.getOrderId())
                    .orElseThrow(() ->
                            new IllegalStateException(
                                    "Existing order not found"
                            )
                    );

            return toOrderResponse(existingOrder);
        }

        // Create a new order
        Order order = new Order();
        order.setIdempotencyKey(idempotencyKey);
        order.setRequestFingerprint(fingerprint);

        BigDecimal totalAmount = BigDecimal.ZERO;

        List<OrderItemRequest> requestedItems =
                request.getItems()
                        .stream()
                        .sorted(Comparator.comparing(
                                OrderItemRequest::getProductId))
                        .toList();

        Set<Long> processedProducts = new HashSet<>();

        // Process each requested product
        for (OrderItemRequest itemRequest : requestedItems) {

            Long productId = itemRequest.getProductId();
            int quantity = itemRequest.getQuantity();

            if (!processedProducts.add(productId)) {
                throw new IllegalArgumentException(
                        "Duplicate product ID: " + productId
                );
            }

            if (quantity <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Quantity must be greater than zero"
                );
            }

            // Lock the product row
            Product product = productRepository
                    .findByIdForUpdate(productId)
                    .orElseThrow(() ->
                            new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Product not found: " + productId
                            )
                    );


            // Validate available stock
            if (product.getStock() < quantity) {
                throw new InsufficientStockException(
                        "Insufficient stock for: " + product.getName()
                );
            }

            // Reduce stock
            product.setStock(product.getStock() - quantity);

            // Create order item
            OrderItem orderItem = new OrderItem();
            orderItem.setProduct(product);
            orderItem.setQuantity(quantity);
            orderItem.setPrice(product.getPrice());

            order.addItem(orderItem);

            // Calculate total
            BigDecimal itemTotal = product.getPrice()
                    .multiply(BigDecimal.valueOf(quantity));

            totalAmount = totalAmount.add(itemTotal);
        }

        order.setTotalAmount(totalAmount);

        // Save order to database
        Order savedOrder = orderRepository.saveAndFlush(order);

        // Link idempotency record with saved order
        record.setOrderId(savedOrder.getId());

        return toOrderResponse(savedOrder);
    }

    // 2. GET ORDER BY ID
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id) {

        Order order = orderRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Order not found with id: " + id
                        )
                );

        return toOrderResponse(order);
    }

    // 3. GET ALL ORDERS



    @Transactional(readOnly = true)
    public Page<OrderResponse> getAllOrders(
            int page,
            int size,
            String sortBy,
            String direction,
            OrderStatus status) {

        // Validate page number
        if (page < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page number cannot be negative"
            );
        }

        // Validate page size
        if (size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page size must be between 1 and 100"
            );
        }

        // Validate sorting field
        if (!List.of("id", "createdAt", "totalAmount", "status")
                .contains(sortBy)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid sort field: " + sortBy
            );
        }

        // Validate sorting direction
        if (!direction.equalsIgnoreCase("asc")
                && !direction.equalsIgnoreCase("desc")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Direction must be asc or desc"
            );
        }

        // Apply sorting
        Sort sort = direction.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();

        // Apply pagination
        Pageable pageable = PageRequest.of(page, size, sort);

        // NEW: Apply status filtering
        Page<Order> orders;

        if (status == null) {
            // No filter: fetch all orders
            orders = orderRepository.findAll(pageable);
        } else {
            // Filter by selected status
            orders = orderRepository.findByStatus(status, pageable);
        }

        // Convert entities to DTOs
        return orders.map(this::toOrderResponse);
    }

    // 4. PROCESS PAYMENT
    @Transactional
    public OrderResponse processPayment(
            Long orderId,
            PaymentRequest request) {

        // Find and lock the order
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Order not found with id: " + orderId
                        )
                );

        // Payment is allowed only for pending orders
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Payment already processed or order is not pending"
            );
        }

        // Simulate payment success or failure
        if (request.success()) {
            order.setStatus(OrderStatus.PAID);
        } else {
            order.setStatus(OrderStatus.PAYMENT_FAILED);
        }

        return toOrderResponse(order);
    }


    // 5. CANCEL ORDER
    @Transactional
    public OrderResponse cancelOrder(Long orderId) {

        Order order = orderRepository
                .findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Order not found with id: " + orderId
                        )
                );

        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order is already cancelled"
            );
        }

        if (order.getStatus() == OrderStatus.PAID) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Paid orders cannot be cancelled without refund"
            );
        }

        // Restore product stock
        for (OrderItem item : order.getItems()) {

            Product product = productRepository
                    .findByIdForUpdate(item.getProduct().getId())
                    .orElseThrow(() ->
                            new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Product not found"
                            )
                    );

            product.setStock(
                    product.getStock() + item.getQuantity()
            );
        }

        order.setStatus(OrderStatus.CANCELLED);

        return toOrderResponse(order);
    }

    // 6. GENERATE REQUEST FINGERPRINT
    private String generateFingerprint(OrderRequest request) {

        return request.getItems()
                .stream()
                .sorted(Comparator.comparing(
                        OrderItemRequest::getProductId))
                .map(item ->
                        item.getProductId() + ":" + item.getQuantity())
                .collect(Collectors.joining("|"));
    }

    // 7. CONVERT ORDER ENTITY TO RESPONSE DTO
    private OrderResponse toOrderResponse(Order order) {

        List<OrderItemResponse> items = order.getItems()
                .stream()
                .map(item -> new OrderItemResponse(
                        item.getProduct().getId(),
                        item.getProduct().getName(),
                        item.getQuantity(),
                        item.getPrice()
                ))
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getCreatedAt(),
                items
        );
    }
    public Page<Order> getOrdersByStatus(
            OrderStatus status,
            Pageable pageable
    ) {
        return orderRepository.findByStatus(status, pageable);
    }
}
