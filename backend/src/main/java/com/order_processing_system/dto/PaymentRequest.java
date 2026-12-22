package com.order_processing_system.dto;

import jakarta.validation.constraints.NotNull;

public record PaymentRequest(
        @NotNull Boolean success
) {
}