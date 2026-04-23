package com.hireconnect.subscription.dto;

import com.hireconnect.subscription.enums.SubscriptionPlan;
import com.hireconnect.subscription.enums.SubscriptionStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class SubscriptionResponse {

    private Integer subscriptionId;
    private UUID recruiterId;
    private SubscriptionPlan plan;
    private String planName;
    private LocalDate startDate;
    private LocalDate endDate;
    private SubscriptionStatus status;
    private BigDecimal amountPaid;
    private String currency;
    private String billingCycle;
    private Integer jobPostingLimit;
    private boolean unlimitedJobPosting;
    private List<String> features;
}
