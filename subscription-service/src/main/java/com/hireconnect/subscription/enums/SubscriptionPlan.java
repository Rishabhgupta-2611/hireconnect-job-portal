package com.hireconnect.subscription.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Getter
@RequiredArgsConstructor
public enum SubscriptionPlan {
    FREE(
            "Free",
            new BigDecimal("0.00"),
            3,
            false,
            List.of(
                    "Up to 3 active job posts",
                    "Basic recruiter dashboard access"
            )
    ),
    PROFESSIONAL(
            "Professional",
            new BigDecimal("999.00"),
            20,
            false,
            List.of(
                    "Up to 20 active job posts",
                    "Priority listing visibility",
                    "Billing dashboard with invoice history"
            )
    ),
    ENTERPRISE(
            "Enterprise",
            new BigDecimal("2999.00"),
            null,
            true,
            List.of(
                    "Unlimited active job posts",
                    "Premium recruiter feature access",
                    "Priority support"
            )
    );

    private final String displayName;
    private final BigDecimal monthlyPrice;
    private final Integer jobPostingLimit;
    private final boolean unlimitedJobPosting;
    private final List<String> features;
}
