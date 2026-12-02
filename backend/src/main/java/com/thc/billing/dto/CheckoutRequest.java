package com.thc.billing.dto;

import com.thc.billing.PaymentMethod;
import jakarta.validation.constraints.NotNull;

public record CheckoutRequest(
        @NotNull(message = "Payment method is required (CARD or UPI)")
        PaymentMethod paymentMethod,

        // Card fields (when paymentMethod == CARD)
        String cardNumber,
        String cardExpiry,
        String cardCvv,
        String cardHolderName,

        // UPI field (when paymentMethod == UPI)
        String upiId,

        // Sandbox simulation flag to test declined/error states
        boolean simulateFailure
) {
}
