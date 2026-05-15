package com.hireconnect.subscription.dto;

import com.hireconnect.subscription.enums.SubscriptionPlan;
import com.hireconnect.subscription.enums.SubscriptionStatus;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SubscriptionLimitResponse {

    private SubscriptionPlan plan;
    private SubscriptionStatus status;
    private Integer jobPostingLimit;
    private boolean unlimitedJobPosting;
    private boolean canPostJob;
}
