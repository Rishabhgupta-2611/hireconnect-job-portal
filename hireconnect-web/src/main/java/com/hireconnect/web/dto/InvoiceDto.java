package com.hireconnect.web.dto;

import com.hireconnect.web.enums.InvoiceStatus;
import com.hireconnect.web.enums.PaymentMethod;
import com.hireconnect.web.enums.SubscriptionPlan;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceDto {

    private Integer invoiceId;
    private Integer subscriptionId;
    private UUID recruiterId;
    private SubscriptionPlan plan;
    private String planName;
    private BigDecimal amount;
    private String currency;
    private String billingCycle;
    private PaymentMethod paymentMode;
    private InvoiceStatus paymentStatus;
    private String transactionId;
    private LocalDateTime paymentDate;
}
