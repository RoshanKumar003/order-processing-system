
package com.order_processing_system.service;

import com.order_processing_system.dto.PaymentRequest;
import com.order_processing_system.dto.OrderResponse;
import com.order_processing_system.entity.Order;
import com.order_processing_system.entity.OrderStatus;
import com.order_processing_system.repository.OrderRepository;
import com.order_processing_system.repository.ProductRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.Mockito.verifyNoInteractions;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Optional;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;
import com.order_processing_system.entity.Product;
import com.order_processing_system.entity.OrderItem;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.anyLong;
import com.order_processing_system.dto.OrderItemRequest;
import com.order_processing_system.dto.OrderRequest;
import com.order_processing_system.entity.IdempotencyRecord;
import com.order_processing_system.exception.InsufficientStockException;

import static org.mockito.ArgumentMatchers.any;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private IdempotencyService idempotencyService;

    @InjectMocks
    private OrderService orderService;

    @Test
    void shouldMarkOrderAsPaidWhenPaymentSucceeds() {

        // 1. Create a fake pending order
        Order order = new Order();
        order.setId(1L);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setTotalAmount(new BigDecimal("1200.00"));
        order.setItems(new ArrayList<>());

        // 2. Tell Mockito what the repository should return
        when(orderRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(order));

        // 3. Create a successful payment request
        PaymentRequest request = new PaymentRequest(true);

        // 4. Call the real service method
        OrderResponse response =
                orderService.processPayment(1L, request);

        // 5. Verify the result
        assertEquals(OrderStatus.PAID, response.status());
        assertEquals(OrderStatus.PAID, order.getStatus());
    }

    @Test
    void shouldRejectPaymentWhenOrderAlreadyPaid() {

        // Step 1: Create an already-paid order
        Order order = new Order();
        order.setId(1L);
        order.setStatus(OrderStatus.PAID);

        // Step 2: Mock the repository response
        when(orderRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(order));

        // Step 3: Create a payment request
        PaymentRequest request = new PaymentRequest(true);

        // Step 4: Verify that the service throws an exception
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.processPayment(1L, request)
        );

        // Step 5: Verify HTTP 409 Conflict
        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

        // Step 6: Verify the order remains PAID
        assertEquals(OrderStatus.PAID, order.getStatus());
    }

    @Test
    void shouldMarkOrderAsPaymentFailedWhenPaymentFails() {

        // Step 1: Create a pending order
        Order order = new Order();
        order.setId(1L);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setTotalAmount(new BigDecimal("1200.00"));
        order.setItems(new ArrayList<>());

        // Step 2: Mock repository
        when(orderRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(order));

        // Step 3: Simulate failed payment
        PaymentRequest request = new PaymentRequest(false);

        // Step 4: Call real service method
        OrderResponse response =
                orderService.processPayment(1L, request);

        // Step 5: Verify payment failed status
        assertEquals(
                OrderStatus.PAYMENT_FAILED,
                response.status()
        );

        // Step 6: Verify entity status
        assertEquals(
                OrderStatus.PAYMENT_FAILED,
                order.getStatus()
        );
    }

    @Test
    void shouldRestoreStockWhenOrderIsCancelled() {

        // Step 1: Create a product with 8 items in stock
        Product product = new Product();
        product.setId(1L);
        product.setName("Wireless Mouse");
        product.setStock(8);
        product.setPrice(new BigDecimal("1200.00"));

        // Step 2: Create an order item
        OrderItem orderItem = new OrderItem();
        orderItem.setProduct(product);
        orderItem.setQuantity(2);
        orderItem.setPrice(new BigDecimal("1200.00"));

        // Step 3: Create a pending order
        Order order = new Order();
        order.setId(1L);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setTotalAmount(new BigDecimal("2400.00"));
        order.setItems(new ArrayList<>(List.of(orderItem)));

        // Step 4: Mock order repository
        when(orderRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(order));

        // Step 5: Mock product repository
        when(productRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(product));

        // Step 6: Call the real cancellation method
        OrderResponse response = orderService.cancelOrder(1L);

        // Step 7: Verify order status
        assertEquals(OrderStatus.CANCELLED, order.getStatus());

        // Step 8: Verify restored stock
        assertEquals(10, product.getStock());

        // Step 9: Verify repository methods were called
        verify(orderRepository).findByIdForUpdate(1L);
        verify(productRepository).findByIdForUpdate(1L);
    }

    @Test
    void shouldRejectCancellationWhenOrderAlreadyPaid() {

        // Step 1: Create an already-paid order
        Order order = new Order();
        order.setId(1L);
        order.setStatus(OrderStatus.PAID);

        // Step 2: Mock order repository
        when(orderRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(order));

        // Step 3: Expect an exception
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.cancelOrder(1L)
        );

        // Step 4: Verify HTTP 409
        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        // Step 5: Verify order remains PAID
        assertEquals(
                OrderStatus.PAID,
                order.getStatus()
        );

        // Step 6: Verify product repository was never called
        verify(productRepository, never())
                .findByIdForUpdate(anyLong());
    }

    @Test
    void shouldThrowNotFoundWhenCancellingMissingOrder() {

        // Step 1: Fake repository returns no order
        when(orderRepository.findByIdForUpdate(99L))
                .thenReturn(Optional.empty());

        // Step 2: Call cancellation and expect exception
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.cancelOrder(99L)
        );

        // Step 3: Verify HTTP 404 Not Found
        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        // Step 4: Verify repository was called once
        verify(orderRepository).findByIdForUpdate(99L);

        // Step 5: Verify no product lookup occurred
        verify(productRepository, never())
                .findByIdForUpdate(anyLong());
    }

    @Test
    void shouldRejectOrderWhenStockIsInsufficient() {

        // Step 1: Create a product with only 5 items
        Product product = new Product();
        product.setId(1L);
        product.setName("Wireless Mouse");
        product.setStock(5);
        product.setPrice(new BigDecimal("1200.00"));

        // Step 2: Customer requests 10 items
        OrderItemRequest itemRequest = new OrderItemRequest();
        itemRequest.setProductId(1L);
        itemRequest.setQuantity(10);

        OrderRequest orderRequest = new OrderRequest();
        orderRequest.setItems(List.of(itemRequest));

        // Step 3: Mock idempotency record
        IdempotencyRecord record = new IdempotencyRecord();
        record.setRequestFingerprint("1:10");

        when(idempotencyService.claimKey("test-key-1", "1:10"))
                .thenReturn(record);

        // Step 4: Mock product repository
        when(productRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(product));

        // Step 5: Expect insufficient stock exception
        InsufficientStockException exception = assertThrows(
                InsufficientStockException.class,
                () -> orderService.createOrder(
                        orderRequest, "test-key-1"
                )
        );

        // Step 6: Verify exception message
        assertEquals(
                "Insufficient stock for: Wireless Mouse",
                exception.getMessage()
        );

        // Step 7: Verify stock was not reduced
        assertEquals(5, product.getStock());

        // Step 8: Verify order was not saved
        verify(orderRepository, never()).saveAndFlush(any(Order.class));
    }


    @Test
    void shouldReturnExistingOrderForSameIdempotencyKey() {

        // Step 1: Create an order request
        OrderItemRequest itemRequest = new OrderItemRequest();
        itemRequest.setProductId(1L);
        itemRequest.setQuantity(2);

        OrderRequest request = new OrderRequest();
        request.setItems(List.of(itemRequest));

        // Step 2: Create an existing idempotency record
        IdempotencyRecord record = new IdempotencyRecord();
        record.setRequestFingerprint("1:2");
        record.setOrderId(10L);

        // Step 3: Create an existing order
        Order existingOrder = new Order();
        existingOrder.setId(10L);
        existingOrder.setStatus(OrderStatus.PENDING_PAYMENT);
        existingOrder.setTotalAmount(new BigDecimal("2400.00"));
        existingOrder.setItems(new ArrayList<>());

        // Step 4: Mock idempotency service
        when(idempotencyService.claimKey("abc123", "1:2"))
                .thenReturn(record);

        // Step 5: Mock existing order lookup
        when(orderRepository.findById(10L))
                .thenReturn(Optional.of(existingOrder));

        // Step 6: Call createOrder()
        OrderResponse response =
                orderService.createOrder(request, "abc123");

        // Step 7: Verify same order ID is returned
        assertEquals(10L, response.orderId());

        // Step 8: Verify no new order was saved
        verify(orderRepository, never())
                .saveAndFlush(any(Order.class));

        // Step 9: Verify no product stock lookup occurred
        verify(productRepository, never())
                .findByIdForUpdate(anyLong());
    }

    @Test
    void shouldRejectSameIdempotencyKeyWithDifferentRequest() {

        // Step 1: Create a new order request
        OrderItemRequest itemRequest = new OrderItemRequest();
        itemRequest.setProductId(1L);
        itemRequest.setQuantity(5);

        OrderRequest request = new OrderRequest();
        request.setItems(List.of(itemRequest));

        // Step 2: Create an existing idempotency record
        IdempotencyRecord record = new IdempotencyRecord();
        record.setRequestFingerprint("1:2");
        record.setOrderId(10L);

        // Step 3: Mock idempotency service
        when(idempotencyService.claimKey("abc123", "1:5"))
                .thenReturn(record);

        // Step 4: Expect HTTP 409 exception
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.createOrder(request, "abc123")
        );

        // Step 5: Verify HTTP 409 Conflict
        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        // Step 6: Verify exception message
        assertEquals(
                "Idempotency-Key already used with different order details",
                exception.getReason()
        );

        // Step 7: Verify no new order was saved
        verify(orderRepository, never())
                .saveAndFlush(any(Order.class));

        // Step 8: Verify no product stock lookup occurred
        verify(productRepository, never())
                .findByIdForUpdate(anyLong());
    }

    @Test
    void shouldRejectMissingIdempotencyKey() {

        // Step 1: Create an order request
        OrderRequest request = new OrderRequest();

        // Step 2: Call createOrder with a null key
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.createOrder(request, null)
        );

        // Step 3: Verify HTTP 400
        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        // Step 4: Verify error message
        assertEquals(
                "Idempotency-Key header is required",
                exception.getReason()
        );

        // Step 5: Verify no idempotency lookup occurred
        verifyNoInteractions(idempotencyService);

        // Step 6: Verify no repository operations occurred
        verifyNoInteractions(orderRepository, productRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void shouldRejectBlankIdempotencyKeys(String key) {

        OrderRequest request = new OrderRequest();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.createOrder(request, key)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                idempotencyService,
                orderRepository,
                productRepository
        );
    }

    @Test
    void shouldRejectIdempotencyKeyLongerThan100Characters() {

        // Step 1: Create a key containing 101 characters
        String longKey = "a".repeat(101);

        // Step 2: Create request
        OrderRequest request = new OrderRequest();

        // Step 3: Expect HTTP 400 exception
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.createOrder(request, longKey)
        );

        // Step 4: Verify HTTP status
        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        // Step 5: Verify no database operations
        verifyNoInteractions(
                idempotencyService,
                orderRepository,
                productRepository
        );
    }

}
