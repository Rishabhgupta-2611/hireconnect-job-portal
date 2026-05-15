package com.hireconnect.subscription.service;

import com.hireconnect.subscription.config.AuthenticatedUser;
import com.hireconnect.subscription.dto.InvoiceResponse;
import com.hireconnect.subscription.dto.RenewSubscriptionRequest;
import com.hireconnect.subscription.dto.SubscriptionLimitResponse;
import com.hireconnect.subscription.dto.SubscriptionPlanResponse;
import com.hireconnect.subscription.dto.SubscriptionRequest;
import com.hireconnect.subscription.dto.SubscriptionResponse;

import java.util.List;
import java.util.UUID;

public interface SubscriptionService {

    List<SubscriptionPlanResponse> getAvailablePlans();

    SubscriptionResponse createSubscription(
            AuthenticatedUser currentUser,
            SubscriptionRequest request
    );

    SubscriptionResponse changePlan(
            Integer subscriptionId,
            AuthenticatedUser currentUser,
            SubscriptionRequest request
    );

    SubscriptionResponse cancelSubscription(
            Integer subscriptionId,
            AuthenticatedUser currentUser
    );

    SubscriptionResponse renewSubscription(
            Integer subscriptionId,
            AuthenticatedUser currentUser,
            RenewSubscriptionRequest request
    );

    SubscriptionResponse getCurrentSubscription(AuthenticatedUser currentUser);

    SubscriptionResponse getCurrentSubscriptionByRecruiter(
            UUID recruiterId,
            AuthenticatedUser currentUser
    );

    SubscriptionResponse getSubscriptionById(
            Integer subscriptionId,
            AuthenticatedUser currentUser
    );

    List<SubscriptionResponse> getOwnSubscriptionHistory(AuthenticatedUser currentUser);

    List<SubscriptionResponse> getSubscriptionsByRecruiter(
            UUID recruiterId,
            AuthenticatedUser currentUser
    );

    List<SubscriptionResponse> getAllSubscriptions();

    SubscriptionLimitResponse getSubscriptionLimits(UUID recruiterId);

    List<InvoiceResponse> getOwnInvoices(AuthenticatedUser currentUser);

    List<InvoiceResponse> getInvoicesByRecruiter(
            UUID recruiterId,
            AuthenticatedUser currentUser
    );

    InvoiceResponse getInvoiceById(
            Integer invoiceId,
            AuthenticatedUser currentUser
    );

    List<InvoiceResponse> getAllInvoices();
}
