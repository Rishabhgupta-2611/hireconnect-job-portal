package com.hireconnect.web.dto;

import com.hireconnect.web.enums.PaymentMethod;
import com.hireconnect.web.enums.SubscriptionPlan;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionRequestDto {

    @NotNull(message = "Please choose a plan")
    private SubscriptionPlan plan;

    private PaymentMethod paymentMode;
}
