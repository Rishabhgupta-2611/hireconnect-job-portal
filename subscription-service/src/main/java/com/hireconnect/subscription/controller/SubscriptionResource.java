package com.hireconnect.subscription.controller;

import com.hireconnect.subscription.config.AuthenticatedUser;
import com.hireconnect.subscription.dto.InvoiceResponse;
import com.hireconnect.subscription.dto.RenewSubscriptionRequest;
import com.hireconnect.subscription.dto.SubscriptionPlanResponse;
import com.hireconnect.subscription.dto.SubscriptionRequest;
import com.hireconnect.subscription.dto.SubscriptionResponse;
import com.hireconnect.subscription.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/subscriptions")
@RequiredArgsConstructor
@Validated
public class SubscriptionResource {

    private final SubscriptionService subscriptionService;

    @GetMapping("/plans")
    public ResponseEntity<List<SubscriptionPlanResponse>> getAvailablePlans() {
        return ResponseEntity.ok(subscriptionService.getAvailablePlans());
    }

    @PostMapping
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<SubscriptionResponse> subscribe(
            Authentication authentication,
            @Valid @RequestBody SubscriptionRequest request
    ) {
        SubscriptionResponse response =
                subscriptionService.createSubscription(currentUser(authentication), request);

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{subscriptionId}")
                .buildAndExpand(response.getSubscriptionId())
                .toUri();

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<SubscriptionResponse>> getAllSubscriptions() {
        return ResponseEntity.ok(subscriptionService.getAllSubscriptions());
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<SubscriptionResponse> getMyCurrentSubscription(Authentication authentication) {
        return ResponseEntity.ok(
                subscriptionService.getCurrentSubscription(currentUser(authentication))
        );
    }

    @GetMapping("/me/history")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<List<SubscriptionResponse>> getMySubscriptionHistory(Authentication authentication) {
        return ResponseEntity.ok(
                subscriptionService.getOwnSubscriptionHistory(currentUser(authentication))
        );
    }

    @GetMapping("/{subscriptionId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ResponseEntity<SubscriptionResponse> getSubscriptionById(
            Authentication authentication,
            @PathVariable Integer subscriptionId
    ) {
        return ResponseEntity.ok(
                subscriptionService.getSubscriptionById(subscriptionId, currentUser(authentication))
        );
    }

    @GetMapping("/recruiter/{recruiterId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ResponseEntity<List<SubscriptionResponse>> getSubscriptionsByRecruiter(
            Authentication authentication,
            @PathVariable UUID recruiterId
    ) {
        return ResponseEntity.ok(
                subscriptionService.getSubscriptionsByRecruiter(recruiterId, currentUser(authentication))
        );
    }

    @GetMapping("/recruiter/{recruiterId}/current")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ResponseEntity<SubscriptionResponse> getCurrentSubscriptionByRecruiter(
            Authentication authentication,
            @PathVariable UUID recruiterId
    ) {
        return ResponseEntity.ok(
                subscriptionService.getCurrentSubscriptionByRecruiter(recruiterId, currentUser(authentication))
        );
    }

    @RequestMapping(path = "/{subscriptionId}/plan", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<SubscriptionResponse> changePlan(
            Authentication authentication,
            @PathVariable Integer subscriptionId,
            @Valid @RequestBody SubscriptionRequest request
    ) {
        return ResponseEntity.ok(
                subscriptionService.changePlan(subscriptionId, currentUser(authentication), request)
        );
    }

    @RequestMapping(path = "/{subscriptionId}/cancel", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<SubscriptionResponse> cancelSubscription(
            Authentication authentication,
            @PathVariable Integer subscriptionId
    ) {
        return ResponseEntity.ok(
                subscriptionService.cancelSubscription(subscriptionId, currentUser(authentication))
        );
    }

    @RequestMapping(path = "/{subscriptionId}/renew", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<SubscriptionResponse> renewSubscription(
            Authentication authentication,
            @PathVariable Integer subscriptionId,
            @RequestBody(required = false) RenewSubscriptionRequest request
    ) {
        return ResponseEntity.ok(
                subscriptionService.renewSubscription(subscriptionId, currentUser(authentication), request)
        );
    }

    @GetMapping("/invoices")
    @PreAuthorize("hasRole('ADMIN')")
    @Hidden
    public ResponseEntity<List<InvoiceResponse>> getAllInvoices() {
        return ResponseEntity.ok(subscriptionService.getAllInvoices());
    }

    @GetMapping("/invoices/me")
    @PreAuthorize("hasRole('RECRUITER')")
    @Hidden
    public ResponseEntity<List<InvoiceResponse>> getMyInvoices(Authentication authentication) {
        return ResponseEntity.ok(
                subscriptionService.getOwnInvoices(currentUser(authentication))
        );
    }

    @GetMapping("/invoices/{invoiceId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @Hidden
    public ResponseEntity<InvoiceResponse> getInvoiceById(
            Authentication authentication,
            @PathVariable Integer invoiceId
    ) {
        return ResponseEntity.ok(
                subscriptionService.getInvoiceById(invoiceId, currentUser(authentication))
        );
    }

    @GetMapping("/invoices/recruiter/{recruiterId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @Hidden
    public ResponseEntity<List<InvoiceResponse>> getInvoicesByRecruiter(
            Authentication authentication,
            @PathVariable UUID recruiterId
    ) {
        return ResponseEntity.ok(
                subscriptionService.getInvoicesByRecruiter(recruiterId, currentUser(authentication))
        );
    }

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("Authenticated user context is missing");
        }
        return user;
    }
}
