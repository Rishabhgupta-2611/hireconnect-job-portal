package com.hireconnect.web.dto;

import com.hireconnect.web.enums.SubscriptionPlan;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionPlanDto {

    private SubscriptionPlan plan;
    private String planName;
    private BigDecimal monthlyPrice;
    private String currency;
    private String billingCycle;
    private Integer jobPostingLimit;
    private boolean unlimitedJobPosting;
    private List<String> features;
}
