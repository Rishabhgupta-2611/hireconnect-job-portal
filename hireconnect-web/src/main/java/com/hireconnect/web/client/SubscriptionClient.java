package com.hireconnect.web.client;

import com.hireconnect.web.dto.InvoiceDto;
import com.hireconnect.web.dto.SubscriptionDto;
import com.hireconnect.web.dto.SubscriptionPlanDto;
import com.hireconnect.web.dto.SubscriptionRequestDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

@FeignClient(
        name = "subscription-service",
        path = "/api/v1/subscriptions",
        configuration = com.hireconnect.web.config.FeignConfig.class
)
public interface SubscriptionClient {

    @GetMapping("/plans")
    List<SubscriptionPlanDto> getAvailablePlans();

    @PostMapping
    SubscriptionDto createSubscription(@RequestBody SubscriptionRequestDto request);

    @GetMapping
    List<SubscriptionDto> getAllSubscriptions();

    @GetMapping("/me")
    SubscriptionDto getCurrentSubscription();

    @GetMapping("/me/history")
    List<SubscriptionDto> getSubscriptionHistory();

    @PatchMapping("/{subscriptionId}/plan")
    SubscriptionDto changePlan(
            @PathVariable("subscriptionId") Integer subscriptionId,
            @RequestBody SubscriptionRequestDto request
    );

    @PatchMapping("/{subscriptionId}/cancel")
    SubscriptionDto cancelSubscription(@PathVariable("subscriptionId") Integer subscriptionId);

    @GetMapping("/invoices")
    List<InvoiceDto> getAllInvoices();

    @GetMapping("/invoices/me")
    List<InvoiceDto> getMyInvoices();
}
