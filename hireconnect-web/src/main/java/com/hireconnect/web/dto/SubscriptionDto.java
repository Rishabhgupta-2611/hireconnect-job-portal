package com.hireconnect.web.dto;

import com.hireconnect.web.enums.SubscriptionPlan;
import com.hireconnect.web.enums.SubscriptionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionDto {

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
