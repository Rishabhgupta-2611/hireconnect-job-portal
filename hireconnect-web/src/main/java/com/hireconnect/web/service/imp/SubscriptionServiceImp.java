package com.hireconnect.web.service.imp;

import com.hireconnect.web.client.SubscriptionClient;
import com.hireconnect.web.dto.InvoiceDto;
import com.hireconnect.web.dto.SubscriptionDto;
import com.hireconnect.web.dto.SubscriptionPlanDto;
import com.hireconnect.web.dto.SubscriptionRequestDto;
import com.hireconnect.web.exception.BadRequestException;
import com.hireconnect.web.exception.ResourceNotFoundException;
import com.hireconnect.web.exception.ServiceUnavailableException;
import com.hireconnect.web.service.SubscriptionService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SubscriptionServiceImp implements SubscriptionService {

    private final SubscriptionClient subscriptionClient;

    @Override
    public SubscriptionDto getCurrentSubscription() {
        try {
            return subscriptionClient.getCurrentSubscription();
        } catch (FeignException.NotFound ex) {
            return null;
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load the current subscription.");
        }
    }

    @Override
    public List<InvoiceDto> getCurrentUserInvoices() {
        try {
            return subscriptionClient.getMyInvoices();
        } catch (FeignException.NotFound ex) {
            return Collections.emptyList();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load invoice history.");
        }
    }

    @Override
    public List<SubscriptionDto> getAllSubscriptions() {
        try {
            return subscriptionClient.getAllSubscriptions();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load subscriptions.");
        }
    }

    @Override
    public List<InvoiceDto> getAllInvoices() {
        try {
            return subscriptionClient.getAllInvoices();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load invoices.");
        }
    }

    @Override
    public SubscriptionDto createSubscription(SubscriptionRequestDto request) {
        try {
            return subscriptionClient.createSubscription(request);
        } catch (FeignException.BadRequest ex) {
            throw new BadRequestException("The selected subscription plan could not be activated.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to activate the selected plan right now.");
        }
    }

    @Override
    public SubscriptionDto changePlan(Integer subscriptionId, SubscriptionRequestDto request) {
        try {
            return subscriptionClient.changePlan(subscriptionId, request);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Subscription not found.");
        } catch (FeignException.BadRequest ex) {
            throw new BadRequestException("The selected subscription plan could not be applied.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to change the subscription right now.");
        }
    }

    @Override
    public SubscriptionDto cancelSubscription(Integer subscriptionId) {
        try {
            return subscriptionClient.cancelSubscription(subscriptionId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Subscription not found.");
        } catch (FeignException.BadRequest ex) {
            throw new BadRequestException("The subscription could not be cancelled.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to cancel the subscription right now.");
        }
    }

    @Override
    public List<SubscriptionPlanDto> getAvailablePlans() {
        try {
            return subscriptionClient.getAvailablePlans();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load available plans.");
        }
    }

    @Override
    public List<SubscriptionDto> getSubscriptionHistory() {
        try {
            return subscriptionClient.getSubscriptionHistory();
        } catch (FeignException.NotFound ex) {
            return Collections.emptyList();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load subscription history.");
        }
    }
}
