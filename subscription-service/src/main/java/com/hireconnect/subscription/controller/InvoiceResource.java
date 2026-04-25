package com.hireconnect.subscription.controller;

import com.hireconnect.subscription.config.AuthenticatedUser;
import com.hireconnect.subscription.dto.InvoiceResponse;
import com.hireconnect.subscription.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/invoices")
@RequiredArgsConstructor
public class InvoiceResource {

    private final SubscriptionService subscriptionService;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<InvoiceResponse>> getAllInvoices() {
        return ResponseEntity.ok(subscriptionService.getAllInvoices());
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<List<InvoiceResponse>> getMyInvoices(Authentication authentication) {
        return ResponseEntity.ok(
                subscriptionService.getOwnInvoices(currentUser(authentication))
        );
    }

    @GetMapping("/{invoiceId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ResponseEntity<InvoiceResponse> getInvoiceById(
            Authentication authentication,
            @PathVariable Integer invoiceId
    ) {
        return ResponseEntity.ok(
                subscriptionService.getInvoiceById(invoiceId, currentUser(authentication))
        );
    }

    @GetMapping("/recruiter/{recruiterId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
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
