package com.hireconnect.web.service;

import com.hireconnect.web.dto.InvoiceDto;
import com.hireconnect.web.dto.SubscriptionDto;
import com.hireconnect.web.dto.SubscriptionPlanDto;
import com.hireconnect.web.dto.SubscriptionRequestDto;

import java.util.List;

public interface SubscriptionService {

    SubscriptionDto getCurrentSubscription();

    List<InvoiceDto> getCurrentUserInvoices();

    List<SubscriptionDto> getAllSubscriptions();

    List<InvoiceDto> getAllInvoices();

    SubscriptionDto createSubscription(SubscriptionRequestDto request);

    SubscriptionDto changePlan(Integer subscriptionId, SubscriptionRequestDto request);

    SubscriptionDto cancelSubscription(Integer subscriptionId);

    List<SubscriptionPlanDto> getAvailablePlans();

    List<SubscriptionDto> getSubscriptionHistory();
}
