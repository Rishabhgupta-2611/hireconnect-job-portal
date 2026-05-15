package com.hireconnect.subscription.controller;

import com.hireconnect.subscription.config.AuthenticatedUser;
import com.hireconnect.subscription.dto.RenewSubscriptionRequest;
import com.hireconnect.subscription.dto.SubscriptionLimitResponse;
import com.hireconnect.subscription.dto.SubscriptionPlanResponse;
import com.hireconnect.subscription.dto.SubscriptionRequest;
import com.hireconnect.subscription.dto.SubscriptionResponse;
import com.hireconnect.subscription.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/subscriptions")
@RequiredArgsConstructor
@Validated
@Tag(name = "Subscriptions", description = "Subscription management APIs")
public class SubscriptionResource {

    private final SubscriptionService subscriptionService;

    @GetMapping("/plans")
    @Operation(summary = "List available subscription plans", description = "Returns all subscription tiers: Free, Professional, Enterprise")
    public ResponseEntity<List<SubscriptionPlanResponse>> getAvailablePlans() {
        return ResponseEntity.ok(subscriptionService.getAvailablePlans());
    }

    @PostMapping
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Create a new subscription", description = "Subscribe to a plan. Free plan does not require paymentMode.")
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
    @Operation(summary = "List all subscriptions (Admin)", description = "Returns all recruiter subscriptions for admin management")
    public ResponseEntity<List<SubscriptionResponse>> getAllSubscriptions() {
        return ResponseEntity.ok(subscriptionService.getAllSubscriptions());
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Get current subscription", description = "Returns the recruiter's current active subscription")
    public ResponseEntity<SubscriptionResponse> getMyCurrentSubscription(Authentication authentication) {
        return ResponseEntity.ok(
                subscriptionService.getCurrentSubscription(currentUser(authentication))
        );
    }

    @GetMapping("/me/history")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Get subscription history", description = "Returns all past and current subscriptions for the authenticated recruiter")
    public ResponseEntity<List<SubscriptionResponse>> getMySubscriptionHistory(Authentication authentication) {
        return ResponseEntity.ok(
                subscriptionService.getOwnSubscriptionHistory(currentUser(authentication))
        );
    }

    @GetMapping("/{subscriptionId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @Operation(summary = "Get subscription by ID")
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
    @Operation(summary = "Get subscriptions by recruiter ID")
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
    @Operation(summary = "Get current subscription by recruiter ID")
    public ResponseEntity<SubscriptionResponse> getCurrentSubscriptionByRecruiter(
            Authentication authentication,
            @PathVariable UUID recruiterId
    ) {
        return ResponseEntity.ok(
                subscriptionService.getCurrentSubscriptionByRecruiter(recruiterId, currentUser(authentication))
        );
    }

    @GetMapping("/recruiter/{recruiterId}/limits")
    @Operation(summary = "Get subscription limits for a recruiter",
            description = "Returns plan, status, jobPostingLimit, unlimitedJobPosting, canPostJob. Used by Job-Service for inter-service checks.")
    public ResponseEntity<SubscriptionLimitResponse> getSubscriptionLimits(
            @PathVariable UUID recruiterId
    ) {
        return ResponseEntity.ok(subscriptionService.getSubscriptionLimits(recruiterId));
    }

    @PatchMapping("/{subscriptionId}/plan")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Change subscription plan", description = "Upgrade or downgrade the current active subscription")
    public ResponseEntity<SubscriptionResponse> changePlan(
            Authentication authentication,
            @PathVariable Integer subscriptionId,
            @Valid @RequestBody SubscriptionRequest request
    ) {
        return ResponseEntity.ok(
                subscriptionService.changePlan(subscriptionId, currentUser(authentication), request)
        );
    }

    @PatchMapping("/{subscriptionId}/cancel")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Cancel subscription", description = "Cancel the current active subscription")
    public ResponseEntity<SubscriptionResponse> cancelSubscription(
            Authentication authentication,
            @PathVariable Integer subscriptionId
    ) {
        return ResponseEntity.ok(
                subscriptionService.cancelSubscription(subscriptionId, currentUser(authentication))
        );
    }

    @PatchMapping("/{subscriptionId}/renew")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Renew subscription", description = "Renew a cancelled, expired, or active subscription")
    public ResponseEntity<SubscriptionResponse> renewSubscription(
            Authentication authentication,
            @PathVariable Integer subscriptionId,
            @RequestBody(required = false) RenewSubscriptionRequest request
    ) {
        return ResponseEntity.ok(
                subscriptionService.renewSubscription(subscriptionId, currentUser(authentication), request)
        );
    }

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("Authenticated user context is missing");
        }
        return user;
    }
}
