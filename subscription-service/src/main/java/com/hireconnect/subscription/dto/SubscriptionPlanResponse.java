package com.hireconnect.subscription.dto;

import com.hireconnect.subscription.enums.SubscriptionPlan;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class SubscriptionPlanResponse {

    private SubscriptionPlan plan;
    private String planName;
    private BigDecimal monthlyPrice;
    private String currency;
    private String billingCycle;
    private Integer jobPostingLimit;
    private boolean unlimitedJobPosting;
    private List<String> features;
}
