package com.hireconnect.subscription.dto;

import com.hireconnect.subscription.enums.PaymentMode;
import com.hireconnect.subscription.enums.PaymentStatus;
import com.hireconnect.subscription.enums.SubscriptionPlan;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class InvoiceResponse {

    private Integer invoiceId;
    private Integer subscriptionId;
    private UUID recruiterId;
    private SubscriptionPlan plan;
    private String planName;
    private BigDecimal amount;
    private String currency;
    private String billingCycle;
    private PaymentMode paymentMode;
    private PaymentStatus paymentStatus;
    private String transactionId;
    private LocalDateTime paymentDate;
}
