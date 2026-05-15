package com.hireconnect.subscription.dto;

import com.hireconnect.subscription.enums.PaymentMode;
import com.hireconnect.subscription.enums.SubscriptionPlan;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SubscriptionRequest {

    @NotNull(message = "Subscription plan is required")
    private SubscriptionPlan plan;

    private PaymentMode paymentMode;
}
