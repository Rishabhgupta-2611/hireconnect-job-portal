package com.hireconnect.subscription.service;

import com.hireconnect.subscription.config.AuthenticatedUser;
import com.hireconnect.subscription.dto.InvoiceResponse;
import com.hireconnect.subscription.dto.RenewSubscriptionRequest;
import com.hireconnect.subscription.dto.SubscriptionLimitResponse;
import com.hireconnect.subscription.dto.SubscriptionPlanResponse;
import com.hireconnect.subscription.dto.SubscriptionRequest;
import com.hireconnect.subscription.dto.SubscriptionResponse;
import com.hireconnect.subscription.entity.Invoice;
import com.hireconnect.subscription.entity.Subscription;
import com.hireconnect.subscription.enums.PaymentMode;
import com.hireconnect.subscription.enums.PaymentStatus;
import com.hireconnect.subscription.enums.SubscriptionPlan;
import com.hireconnect.subscription.enums.SubscriptionStatus;
import com.hireconnect.subscription.exception.InvalidSubscriptionStateException;
import com.hireconnect.subscription.exception.ResourceNotFoundException;
import com.hireconnect.subscription.exception.SubscriptionAlreadyExistsException;
import com.hireconnect.subscription.repository.InvoiceRepository;
import com.hireconnect.subscription.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SubscriptionServiceImpl implements SubscriptionService {

    private static final String DEFAULT_CURRENCY = "INR";
    private static final String DEFAULT_BILLING_CYCLE = "MONTHLY";

    private final SubscriptionRepository subscriptionRepository;
    private final InvoiceRepository invoiceRepository;

    @Override
    public List<SubscriptionPlanResponse> getAvailablePlans() {
        return List.of(SubscriptionPlan.values()).stream()
                .map(this::mapPlan)
                .toList();
    }

    @Override
    @Transactional
    public SubscriptionResponse createSubscription(
            AuthenticatedUser currentUser,
            SubscriptionRequest request
    ) {
        UUID recruiterId = requireRecruiter(currentUser).userId();

        findActiveSubscription(recruiterId).ifPresent(subscription -> {
            throw new SubscriptionAlreadyExistsException(
                    "Recruiter already has an active subscription. Use the change-plan endpoint to upgrade or downgrade."
            );
        });

        Subscription savedSubscription = subscriptionRepository.save(
                buildSubscription(recruiterId, request.getPlan(), LocalDate.now())
        );

        createInvoiceIfRequired(savedSubscription, request.getPaymentMode());
        return mapSubscription(savedSubscription);
    }

    @Override
    @Transactional
    public SubscriptionResponse changePlan(
            Integer subscriptionId,
            AuthenticatedUser currentUser,
            SubscriptionRequest request
    ) {
        Subscription currentSubscription = getOwnedSubscription(subscriptionId, currentUser);
        syncExpiredStatus(currentSubscription);

        if (currentSubscription.getStatus() != SubscriptionStatus.ACTIVE || !currentSubscription.isActive()) {
            throw new InvalidSubscriptionStateException("Only active subscriptions can be upgraded or downgraded");
        }

        if (currentSubscription.getPlan() == request.getPlan()) {
            throw new InvalidSubscriptionStateException("Subscription is already on the requested plan");
        }

        currentSubscription.setStatus(SubscriptionStatus.CANCELLED);
        currentSubscription.setEndDate(LocalDate.now());
        subscriptionRepository.save(currentSubscription);

        Subscription replacement = subscriptionRepository.save(
                buildSubscription(currentSubscription.getRecruiterId(), request.getPlan(), LocalDate.now())
        );

        createInvoiceIfRequired(replacement, request.getPaymentMode());
        return mapSubscription(replacement);
    }

    @Override
    @Transactional
    public SubscriptionResponse cancelSubscription(
            Integer subscriptionId,
            AuthenticatedUser currentUser
    ) {
        Subscription subscription = getOwnedSubscription(subscriptionId, currentUser);
        syncExpiredStatus(subscription);

        if (subscription.getStatus() != SubscriptionStatus.ACTIVE || !subscription.isActive()) {
            throw new InvalidSubscriptionStateException("Only active subscriptions can be cancelled");
        }

        subscription.setStatus(SubscriptionStatus.CANCELLED);
        subscription.setEndDate(LocalDate.now());

        return mapSubscription(subscriptionRepository.save(subscription));
    }

    @Override
    @Transactional
    public SubscriptionResponse renewSubscription(
            Integer subscriptionId,
            AuthenticatedUser currentUser,
            RenewSubscriptionRequest request
    ) {
        Subscription subscription = getOwnedSubscription(subscriptionId, currentUser);
        syncExpiredStatus(subscription);

        LocalDate today = LocalDate.now();

        if (subscription.getStatus() == SubscriptionStatus.CANCELLED
                || subscription.getStatus() == SubscriptionStatus.EXPIRED) {
            subscription.setStartDate(today);
            subscription.setEndDate(today.plusMonths(1));
            subscription.setStatus(SubscriptionStatus.ACTIVE);
        } else if (subscription.getStatus() == SubscriptionStatus.ACTIVE) {
            subscription.setEndDate(subscription.getEndDate().plusMonths(1));
        } else {
            throw new InvalidSubscriptionStateException("Subscription cannot be renewed from its current state");
        }

        subscription.setAmountPaid(subscription.getPlan().getMonthlyPrice());

        Subscription renewedSubscription = subscriptionRepository.save(subscription);
        createInvoiceIfRequired(renewedSubscription, request != null ? request.getPaymentMode() : null);

        return mapSubscription(renewedSubscription);
    }

    @Override
    public SubscriptionResponse getCurrentSubscription(AuthenticatedUser currentUser) {
        UUID recruiterId = requireRecruiter(currentUser).userId();
        return mapSubscription(findActiveSubscription(recruiterId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("No active subscription found for recruiter: " + recruiterId)
                ));
    }

    @Override
    public SubscriptionResponse getCurrentSubscriptionByRecruiter(
            UUID recruiterId,
            AuthenticatedUser currentUser
    ) {
        assertCanAccessRecruiter(recruiterId, currentUser);
        return mapSubscription(findActiveSubscription(recruiterId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("No active subscription found for recruiter: " + recruiterId)
                ));
    }

    @Override
    public SubscriptionResponse getSubscriptionById(
            Integer subscriptionId,
            AuthenticatedUser currentUser
    ) {
        return mapSubscription(getOwnedSubscription(subscriptionId, currentUser));
    }

    @Override
    public List<SubscriptionResponse> getOwnSubscriptionHistory(AuthenticatedUser currentUser) {
        return getSubscriptionsByRecruiter(requireRecruiter(currentUser).userId(), currentUser);
    }

    @Override
    public List<SubscriptionResponse> getSubscriptionsByRecruiter(
            UUID recruiterId,
            AuthenticatedUser currentUser
    ) {
        assertCanAccessRecruiter(recruiterId, currentUser);

        return subscriptionRepository
                .findAllByRecruiterIdOrderByStartDateDescSubscriptionIdDesc(recruiterId)
                .stream()
                .map(this::syncExpiredStatus)
                .map(this::mapSubscription)
                .toList();
    }

    @Override
    public List<SubscriptionResponse> getAllSubscriptions() {
        return subscriptionRepository.findAll()
                .stream()
                .map(this::syncExpiredStatus)
                .sorted((left, right) -> right.getStartDate().compareTo(left.getStartDate()))
                .map(this::mapSubscription)
                .toList();
    }

    @Override
    public SubscriptionLimitResponse getSubscriptionLimits(UUID recruiterId) {
        Optional<Subscription> activeSub = findActiveSubscription(recruiterId);

        if (activeSub.isEmpty()) {
            return SubscriptionLimitResponse.builder()
                    .plan(SubscriptionPlan.FREE)
                    .status(SubscriptionStatus.EXPIRED)
                    .jobPostingLimit(SubscriptionPlan.FREE.getJobPostingLimit())
                    .unlimitedJobPosting(false)
                    .canPostJob(true)
                    .build();
        }

        Subscription subscription = activeSub.get();
        SubscriptionPlan plan = subscription.getPlan();

        return SubscriptionLimitResponse.builder()
                .plan(plan)
                .status(subscription.getStatus())
                .jobPostingLimit(plan.getJobPostingLimit())
                .unlimitedJobPosting(plan.isUnlimitedJobPosting())
                .canPostJob(true)
                .build();
    }

    @Override
    public List<InvoiceResponse> getOwnInvoices(AuthenticatedUser currentUser) {
        return getInvoicesByRecruiter(requireRecruiter(currentUser).userId(), currentUser);
    }

    @Override
    public List<InvoiceResponse> getInvoicesByRecruiter(
            UUID recruiterId,
            AuthenticatedUser currentUser
    ) {
        assertCanAccessRecruiter(recruiterId, currentUser);

        return invoiceRepository.findAllByRecruiterIdOrderByPaymentDateDescInvoiceIdDesc(recruiterId)
                .stream()
                .map(this::mapInvoice)
                .toList();
    }

    @Override
    public InvoiceResponse getInvoiceById(
            Integer invoiceId,
            AuthenticatedUser currentUser
    ) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        assertCanAccessRecruiter(invoice.getRecruiterId(), currentUser);
        return mapInvoice(invoice);
    }

    @Override
    public List<InvoiceResponse> getAllInvoices() {
        return invoiceRepository.findAllByOrderByPaymentDateDescInvoiceIdDesc()
                .stream()
                .map(this::mapInvoice)
                .toList();
    }

    private Subscription buildSubscription(UUID recruiterId, SubscriptionPlan plan, LocalDate startDate) {
        return Subscription.builder()
                .recruiterId(recruiterId)
                .plan(plan)
                .startDate(startDate)
                .endDate(startDate.plusMonths(1))
                .status(SubscriptionStatus.ACTIVE)
                .amountPaid(plan.getMonthlyPrice())
                .build();
    }

    private Optional<Subscription> findActiveSubscription(UUID recruiterId) {
        return subscriptionRepository
                .findAllByRecruiterIdAndStatusOrderByStartDateDescSubscriptionIdDesc(
                        recruiterId,
                        SubscriptionStatus.ACTIVE
                )
                .stream()
                .map(this::syncExpiredStatus)
                .filter(Subscription::isActive)
                .findFirst();
    }

    private Subscription getOwnedSubscription(Integer subscriptionId, AuthenticatedUser currentUser) {
        Subscription subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Subscription not found with id: " + subscriptionId)
                );

        assertCanAccessRecruiter(subscription.getRecruiterId(), currentUser);
        return syncExpiredStatus(subscription);
    }

    private Subscription syncExpiredStatus(Subscription subscription) {
        if (subscription.getStatus() == SubscriptionStatus.ACTIVE
                && subscription.isExpiredRelativeTo(LocalDate.now())) {
            subscription.setStatus(SubscriptionStatus.EXPIRED);
            return subscriptionRepository.save(subscription);
        }

        return subscription;
    }

    private void createInvoiceIfRequired(Subscription subscription, PaymentMode requestedPaymentMode) {
        if (subscription.getPlan().getMonthlyPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        PaymentMode paymentMode = resolvePaymentMode(subscription.getPlan(), requestedPaymentMode);

        Invoice invoice = Invoice.builder()
                .subscriptionId(subscription.getSubscriptionId())
                .recruiterId(subscription.getRecruiterId())
                .plan(subscription.getPlan())
                .amount(subscription.getAmountPaid())
                .paymentDate(LocalDateTime.now())
                .paymentMode(paymentMode)
                .paymentStatus(PaymentStatus.COMPLETED)
                .transactionId("TXN-" + UUID.randomUUID().toString().replace("-", "").toUpperCase())
                .currency(DEFAULT_CURRENCY)
                .build();

        invoiceRepository.save(invoice);
    }

    private PaymentMode resolvePaymentMode(SubscriptionPlan plan, PaymentMode requestedPaymentMode) {
        if (plan.getMonthlyPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return requestedPaymentMode != null ? requestedPaymentMode : PaymentMode.WALLET;
        }

        if (requestedPaymentMode == null) {
            throw new IllegalArgumentException("Payment mode is required for paid subscription plans");
        }

        return requestedPaymentMode;
    }

    private AuthenticatedUser requireRecruiter(AuthenticatedUser currentUser) {
        if (!"RECRUITER".equalsIgnoreCase(currentUser.role())) {
            throw new AccessDeniedException("Recruiter role is required for this operation");
        }
        return currentUser;
    }

    private void assertCanAccessRecruiter(UUID recruiterId, AuthenticatedUser currentUser) {
        if ("ADMIN".equalsIgnoreCase(currentUser.role())) {
            return;
        }

        if ("RECRUITER".equalsIgnoreCase(currentUser.role()) && recruiterId.equals(currentUser.userId())) {
            return;
        }

        throw new AccessDeniedException("You are not allowed to access another recruiter's subscription data");
    }

    private SubscriptionPlanResponse mapPlan(SubscriptionPlan plan) {
        return SubscriptionPlanResponse.builder()
                .plan(plan)
                .planName(plan.getDisplayName())
                .monthlyPrice(plan.getMonthlyPrice())
                .currency(DEFAULT_CURRENCY)
                .billingCycle(DEFAULT_BILLING_CYCLE)
                .jobPostingLimit(plan.getJobPostingLimit())
                .unlimitedJobPosting(plan.isUnlimitedJobPosting())
                .features(plan.getFeatures())
                .build();
    }

    private SubscriptionResponse mapSubscription(Subscription subscription) {
        SubscriptionPlan plan = subscription.getPlan();

        return SubscriptionResponse.builder()
                .subscriptionId(subscription.getSubscriptionId())
                .recruiterId(subscription.getRecruiterId())
                .plan(plan)
                .planName(plan.getDisplayName())
                .startDate(subscription.getStartDate())
                .endDate(subscription.getEndDate())
                .status(subscription.getStatus())
                .amountPaid(subscription.getAmountPaid())
                .currency(DEFAULT_CURRENCY)
                .billingCycle(DEFAULT_BILLING_CYCLE)
                .jobPostingLimit(plan.getJobPostingLimit())
                .unlimitedJobPosting(plan.isUnlimitedJobPosting())
                .features(plan.getFeatures())
                .build();
    }

    private InvoiceResponse mapInvoice(Invoice invoice) {
        return InvoiceResponse.builder()
                .invoiceId(invoice.getInvoiceId())
                .subscriptionId(invoice.getSubscriptionId())
                .recruiterId(invoice.getRecruiterId())
                .plan(invoice.getPlan())
                .planName(invoice.getPlan().getDisplayName())
                .amount(invoice.getAmount())
                .currency(invoice.getCurrency())
                .billingCycle(DEFAULT_BILLING_CYCLE)
                .paymentMode(invoice.getPaymentMode())
                .paymentStatus(invoice.getPaymentStatus())
                .transactionId(invoice.getTransactionId())
                .paymentDate(invoice.getPaymentDate())
                .build();
    }
}
