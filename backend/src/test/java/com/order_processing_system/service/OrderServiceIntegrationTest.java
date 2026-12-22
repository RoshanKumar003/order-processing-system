

package com.order_processing_system.service;

import com.order_processing_system.dto.OrderRequest;
import com.order_processing_system.dto.OrderItemRequest;
import com.order_processing_system.dto.OrderResponse;
import com.order_processing_system.entity.Product;
import com.order_processing_system.exception.InsufficientStockException;
import com.order_processing_system.repository.ProductRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import com.order_processing_system.dto.PaymentRequest;
import com.order_processing_system.entity.Order;
import com.order_processing_system.entity.OrderStatus;
import com.order_processing_system.repository.OrderRepository;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OrderServiceIntegrationTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private EntityManager entityManager;
    @Autowired
    private OrderRepository orderRepository;
    @Test
    void shouldCreateOrderAndReduceStock() {

        // STEP 1: Create a product
        Product product = new Product();
        product.setName("Gaming Mouse");
        product.setPrice(new BigDecimal("1500.00"));
        product.setStock(10);

        Product savedProduct =
                productRepository.saveAndFlush(product);

        Long productId = savedProduct.getId();

        entityManager.clear();

        // STEP 2: Create an order item
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(productId);
        item.setQuantity(3);

        // STEP 3: Create order request
        OrderRequest request = new OrderRequest();
        request.setItems(List.of(item));

        // STEP 4: Generate a unique idempotency key
        String idempotencyKey = UUID.randomUUID().toString();

        // STEP 5: Create order
        OrderResponse response =
                orderService.createOrder(request, idempotencyKey);

        // STEP 6: Verify order was created
        assertNotNull(response);
        assertNotNull(response.orderId());

        assertEquals(
                "PENDING_PAYMENT",
                response.status().toString()
        );

        // STEP 7: Flush and clear persistence context
        entityManager.flush();
        entityManager.clear();

        // STEP 8: Retrieve product from MySQL
        Product updatedProduct = productRepository
                .findById(productId)
                .orElseThrow();

        // STEP 9: Verify stock deduction
        assertEquals(7, updatedProduct.getStock());
    }

    @Test
    void shouldRejectOrderWhenStockIsInsufficient() {

        // Step 1: Create a product with stock 5
        Product product = new Product();
        product.setName("Gaming Keyboard");
        product.setPrice(new BigDecimal("2500.00"));
        product.setStock(5);

        Product savedProduct =
                productRepository.saveAndFlush(product);

        Long productId = savedProduct.getId();

        entityManager.clear();

        // Step 2: Request 10 units
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(productId);
        item.setQuantity(10);

        OrderRequest request = new OrderRequest();
        request.setItems(List.of(item));

        // Step 3: Generate idempotency key
        String key = UUID.randomUUID().toString();

        // Step 4: Verify exception is thrown
        assertThrows(
                InsufficientStockException.class,
                () -> orderService.createOrder(request, key)
        );

        // Step 5: Clear persistence context
        entityManager.clear();

        // Step 6: Retrieve product again
        Product updatedProduct =
                productRepository.findById(productId)
                        .orElseThrow();

        // Step 7: Stock should remain unchanged
        assertEquals(5, updatedProduct.getStock());
    }


    @Test
    void shouldRejectSameKeyWithDifferentRequest() {

        // Step 1: Create product
        Product product = new Product();
        product.setName("Gaming Mouse");
        product.setPrice(new BigDecimal("1500.00"));
        product.setStock(10);

        Product savedProduct =
                productRepository.saveAndFlush(product);

        Long productId = savedProduct.getId();

        entityManager.clear();

        // Step 2: First request - quantity 2
        OrderItemRequest item1 = new OrderItemRequest();
        item1.setProductId(productId);
        item1.setQuantity(2);

        OrderRequest request1 = new OrderRequest();
        request1.setItems(List.of(item1));

        // Step 3: Second request - quantity 5
        OrderItemRequest item2 = new OrderItemRequest();
        item2.setProductId(productId);
        item2.setQuantity(5);

        OrderRequest request2 = new OrderRequest();
        request2.setItems(List.of(item2));

        // Step 4: Same idempotency key
        String key = UUID.randomUUID().toString();

        // Step 5: First request succeeds
        OrderResponse firstResponse =
                orderService.createOrder(request1, key);

        assertNotNull(firstResponse.orderId());

        // Step 6: Second request should fail
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.createOrder(request2, key)
        );

        // Step 7: Verify HTTP 409 Conflict
        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        // Step 8: Verify stock deducted only once
        entityManager.clear();

        Product updatedProduct =
                productRepository.findById(productId)
                        .orElseThrow();

        assertEquals(8, updatedProduct.getStock());
    }

    @Test
    void shouldProcessPaymentSuccessfully() {

        // Step 1: Create product
        Product product = new Product();
        product.setName("Gaming Mouse");
        product.setPrice(new BigDecimal("1500.00"));
        product.setStock(10);

        Product savedProduct =
                productRepository.saveAndFlush(product);

        Long productId = savedProduct.getId();

        entityManager.clear();

        // Step 2: Create order item
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(productId);
        item.setQuantity(2);

        OrderRequest orderRequest = new OrderRequest();
        orderRequest.setItems(List.of(item));

        // Step 3: Create order
        String key = UUID.randomUUID().toString();

        OrderResponse createdOrder =
                orderService.createOrder(orderRequest, key);

        Long orderId = createdOrder.orderId();

        // Step 4: Verify initial status
        assertEquals(
                OrderStatus.PENDING_PAYMENT,
                createdOrder.status()
        );

        // Step 5: Create successful payment request
        PaymentRequest paymentRequest =
                new PaymentRequest(true);

        // Step 6: Process payment
        OrderResponse paymentResponse =
                orderService.processPayment(orderId, paymentRequest);

        // Step 7: Verify payment status
        assertEquals(
                OrderStatus.PAID,
                paymentResponse.status()
        );

        // Step 8: Flush and clear
        entityManager.flush();
        entityManager.clear();

        // Step 9: Retrieve order from MySQL
        Order savedOrder = orderRepository
                .findById(orderId)
                .orElseThrow();

        // Step 10: Verify database status
        assertEquals(
                OrderStatus.PAID,
                savedOrder.getStatus()
        );
    }


    @Test
    void shouldMarkPaymentAsFailed() {

        // Step 1: Create product
        Product product = new Product();
        product.setName("Keyboard");
        product.setPrice(new BigDecimal("2000.00"));
        product.setStock(10);

        Product savedProduct =
                productRepository.saveAndFlush(product);

        // Step 2: Create order request
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(savedProduct.getId());
        item.setQuantity(2);

        OrderRequest request = new OrderRequest();
        request.setItems(List.of(item));

        // Step 3: Create order
        OrderResponse createdOrder =
                orderService.createOrder(
                        request,
                        UUID.randomUUID().toString()
                );

        Long orderId = createdOrder.orderId();

        // Step 4: Simulate failed payment
        PaymentRequest paymentRequest =
                new PaymentRequest(false);

        OrderResponse response =
                orderService.processPayment(orderId, paymentRequest);

        // Step 5: Verify status
        assertEquals(
                OrderStatus.PAYMENT_FAILED,
                response.status()
        );

        // Step 6: Verify database
        entityManager.flush();
        entityManager.clear();

        Order savedOrder = orderRepository
                .findById(orderId)
                .orElseThrow();

        assertEquals(
                OrderStatus.PAYMENT_FAILED,
                savedOrder.getStatus()
        );
    }

    @Test
    void shouldRejectDuplicatePayment() {

        // Step 1: Create product
        Product product = new Product();
        product.setName("Mouse");
        product.setPrice(new BigDecimal("1200.00"));
        product.setStock(10);

        Product savedProduct =
                productRepository.saveAndFlush(product);

        // Step 2: Create order request
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(savedProduct.getId());
        item.setQuantity(1);

        OrderRequest request = new OrderRequest();
        request.setItems(List.of(item));

        // Step 3: Create order
        OrderResponse createdOrder =
                orderService.createOrder(
                        request,
                        UUID.randomUUID().toString()
                );

        Long orderId = createdOrder.orderId();

        // Step 4: First payment succeeds
        OrderResponse firstPayment =
                orderService.processPayment(
                        orderId,
                        new PaymentRequest(true)
                );

        assertEquals(
                OrderStatus.PAID,
                firstPayment.status()
        );

        // Step 5: Attempt payment again
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.processPayment(
                        orderId,
                        new PaymentRequest(true)
                )
        );

        // Step 6: Verify HTTP 409
        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldCancelOrderAndRestoreStock() {

        // Step 1: Create product
        Product product = new Product();
        product.setName("Gaming Mouse");
        product.setPrice(new BigDecimal("1500.00"));
        product.setStock(10);

        Product savedProduct =
                productRepository.saveAndFlush(product);

        Long productId = savedProduct.getId();

        // Step 2: Create order request
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(productId);
        item.setQuantity(3);

        OrderRequest request = new OrderRequest();
        request.setItems(List.of(item));

        // Step 3: Create order
        OrderResponse createdOrder =
                orderService.createOrder(
                        request,
                        UUID.randomUUID().toString()
                );

        Long orderId = createdOrder.orderId();

        // Step 4: Verify stock decreased
        entityManager.flush();
        entityManager.clear();

        Product afterOrder = productRepository
                .findById(productId)
                .orElseThrow();

        assertEquals(7, afterOrder.getStock());

        // Step 5: Cancel order
        OrderResponse cancelledOrder =
                orderService.cancelOrder(orderId);

        // Step 6: Verify cancellation status
        assertEquals(
                OrderStatus.CANCELLED,
                cancelledOrder.status()
        );

        // Step 7: Flush and clear
        entityManager.flush();
        entityManager.clear();

        // Step 8: Verify stock restored
        Product restoredProduct = productRepository
                .findById(productId)
                .orElseThrow();

        assertEquals(10, restoredProduct.getStock());

        // Step 9: Verify order status in database
        Order savedOrder = orderRepository
                .findById(orderId)
                .orElseThrow();

        assertEquals(
                OrderStatus.CANCELLED,
                savedOrder.getStatus()
        );
    }

    @Test
    void shouldRejectCancellationOfPaidOrder() {

        // Step 1: Create product
        Product product = new Product();
        product.setName("Keyboard");
        product.setPrice(new BigDecimal("2500.00"));
        product.setStock(10);

        Product savedProduct =
                productRepository.saveAndFlush(product);

        // Step 2: Create order request
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(savedProduct.getId());
        item.setQuantity(2);

        OrderRequest request = new OrderRequest();
        request.setItems(List.of(item));

        // Step 3: Create order
        OrderResponse createdOrder =
                orderService.createOrder(
                        request,
                        UUID.randomUUID().toString()
                );

        Long orderId = createdOrder.orderId();

        // Step 4: Process successful payment
        OrderResponse paidOrder =
                orderService.processPayment(
                        orderId,
                        new PaymentRequest(true)
                );

        assertEquals(
                OrderStatus.PAID,
                paidOrder.status()
        );

        // Step 5: Attempt cancellation
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.cancelOrder(orderId)
        );

        // Step 6: Verify HTTP 409
        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }


}


