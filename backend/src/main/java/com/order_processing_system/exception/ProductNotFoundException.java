package com.order_processing_system.exception;
import com.order_processing_system.dto.ErrorResponse;
import java.time.LocalDateTime;
public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(String message) {
        super(message);
    }
}