package com.hireconnect.subscription.dto;

import com.hireconnect.subscription.enums.PaymentMode;
import lombok.Data;

@Data
public class RenewSubscriptionRequest {

    private PaymentMode paymentMode;
}
