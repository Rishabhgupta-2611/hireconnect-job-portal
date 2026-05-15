package com.hireconnect.subscription.service;

import com.hireconnect.subscription.config.AuthenticatedUser;
import com.hireconnect.subscription.dto.RenewSubscriptionRequest;
import com.hireconnect.subscription.dto.SubscriptionRequest;
import com.hireconnect.subscription.entity.Invoice;
import com.hireconnect.subscription.entity.Subscription;
import com.hireconnect.subscription.enums.PaymentMode;
import com.hireconnect.subscription.enums.SubscriptionPlan;
import com.hireconnect.subscription.enums.SubscriptionStatus;
import com.hireconnect.subscription.exception.InvalidSubscriptionStateException;
import com.hireconnect.subscription.exception.SubscriptionAlreadyExistsException;
import com.hireconnect.subscription.repository.InvoiceRepository;
import com.hireconnect.subscription.repository.SubscriptionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionServiceImplTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @InjectMocks
    private SubscriptionServiceImpl subscriptionService;

    @Test
    void createSubscriptionPersistsSubscriptionAndInvoiceForPaidPlans() {
        UUID recruiterId = UUID.randomUUID();
        SubscriptionRequest request = new SubscriptionRequest();
        request.setPlan(SubscriptionPlan.PROFESSIONAL);
        request.setPaymentMode(PaymentMode.CARD);

        when(subscriptionRepository.findAllByRecruiterIdAndStatusOrderByStartDateDescSubscriptionIdDesc(
                recruiterId,
                SubscriptionStatus.ACTIVE
        )).thenReturn(List.of());
        when(subscriptionRepository.save(any(Subscription.class))).thenAnswer(invocation -> {
            Subscription subscription = invocation.getArgument(0);
            subscription.setSubscriptionId(10);
            return subscription;
        });

        var response = subscriptionService.createSubscription(recruiter(
                recruiterId), request);

        ArgumentCaptor<Invoice> invoiceCaptor = ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository).save(invoiceCaptor.capture());

        assertThat(response.getSubscriptionId()).isEqualTo(10);
        assertThat(response.getPlan()).isEqualTo(SubscriptionPlan.PROFESSIONAL);
        assertThat(invoiceCaptor.getValue().getPaymentMode()).isEqualTo(PaymentMode.CARD);
        assertThat(invoiceCaptor.getValue().getAmount()).isEqualByComparingTo(new BigDecimal("999.00"));
    }

    @Test
    void createSubscriptionRejectsRecruitersWithExistingActivePlan() {
        UUID recruiterId = UUID.randomUUID();
        SubscriptionRequest request = new SubscriptionRequest();
        request.setPlan(SubscriptionPlan.FREE);

        when(subscriptionRepository.findAllByRecruiterIdAndStatusOrderByStartDateDescSubscriptionIdDesc(
                recruiterId,
                SubscriptionStatus.ACTIVE
        )).thenReturn(List.of(activeSubscription(1, recruiterId, SubscriptionPlan.FREE)));

        assertThatThrownBy(() -> subscriptionService.createSubscription(recruiter(recruiterId), request))
                .isInstanceOf(SubscriptionAlreadyExistsException.class)
                .hasMessageContaining("Recruiter already has an active subscription");

        verify(subscriptionRepository, never()).save(any(Subscription.class));
    }

    @Test
    void changePlanCancelsCurrentSubscriptionAndCreatesReplacement() {
        UUID recruiterId = UUID.randomUUID();
        Subscription current = activeSubscription(1, recruiterId, SubscriptionPlan.PROFESSIONAL);
        SubscriptionRequest request = new SubscriptionRequest();
        request.setPlan(SubscriptionPlan.ENTERPRISE);
        request.setPaymentMode(PaymentMode.WALLET);

        when(subscriptionRepository.findById(1)).thenReturn(Optional.of(current));
        when(subscriptionRepository.save(any(Subscription.class))).thenAnswer(invocation -> {
            Subscription subscription = invocation.getArgument(0);
            if (subscription.getSubscriptionId() == null) {
                subscription.setSubscriptionId(2);
            }
            return subscription;
        });

        var response = subscriptionService.changePlan(1, recruiter(recruiterId), request);

        assertThat(current.getStatus()).isEqualTo(SubscriptionStatus.CANCELLED);
        assertThat(response.getSubscriptionId()).isEqualTo(2);
        assertThat(response.getPlan()).isEqualTo(SubscriptionPlan.ENTERPRISE);
        verify(invoiceRepository).save(any(Invoice.class));
    }

    @Test
    void renewSubscriptionExtendsActivePlanByOneMonth() {
        UUID recruiterId = UUID.randomUUID();
        Subscription current = activeSubscription(1, recruiterId, SubscriptionPlan.PROFESSIONAL);
        LocalDate originalEndDate = current.getEndDate();
        RenewSubscriptionRequest request = new RenewSubscriptionRequest();
        request.setPaymentMode(PaymentMode.CARD);

        when(subscriptionRepository.findById(1)).thenReturn(Optional.of(current));
        when(subscriptionRepository.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = subscriptionService.renewSubscription(1, recruiter(recruiterId), request);

        assertThat(current.getEndDate()).isEqualTo(originalEndDate.plusMonths(1));
        assertThat(response.getAmountPaid()).isEqualByComparingTo(SubscriptionPlan.PROFESSIONAL.getMonthlyPrice());
    }

    @Test
    void changePlanRejectsRequestForCurrentPlan() {
        UUID recruiterId = UUID.randomUUID();
        Subscription current = activeSubscription(1, recruiterId, SubscriptionPlan.PROFESSIONAL);
        SubscriptionRequest request = new SubscriptionRequest();
        request.setPlan(SubscriptionPlan.PROFESSIONAL);
        request.setPaymentMode(PaymentMode.CARD);

        when(subscriptionRepository.findById(1)).thenReturn(Optional.of(current));

        assertThatThrownBy(() -> subscriptionService.changePlan(1, recruiter(recruiterId), request))
                .isInstanceOf(InvalidSubscriptionStateException.class)
                .hasMessage("Subscription is already on the requested plan");
    }

    @Test
    void getSubscriptionLimitsFallsBackToFreeTierWhenNoActiveSubscriptionExists() {
        UUID recruiterId = UUID.randomUUID();
        when(subscriptionRepository.findAllByRecruiterIdAndStatusOrderByStartDateDescSubscriptionIdDesc(
                recruiterId,
                SubscriptionStatus.ACTIVE
        )).thenReturn(List.of());

        var response = subscriptionService.getSubscriptionLimits(recruiterId);

        assertThat(response.getPlan()).isEqualTo(SubscriptionPlan.FREE);
        assertThat(response.getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
        assertThat(response.getJobPostingLimit()).isEqualTo(SubscriptionPlan.FREE.getJobPostingLimit());
    }

    private AuthenticatedUser recruiter(UUID recruiterId) {
        return new AuthenticatedUser(recruiterId, "recruiter@hireconnect.test", "RECRUITER");
    }

    private Subscription activeSubscription(Integer id, UUID recruiterId, SubscriptionPlan plan) {
        return Subscription.builder()
                .subscriptionId(id)
                .recruiterId(recruiterId)
                .plan(plan)
                .startDate(LocalDate.now().minusDays(3))
                .endDate(LocalDate.now().plusDays(27))
                .status(SubscriptionStatus.ACTIVE)
                .amountPaid(plan.getMonthlyPrice())
                .build();
    }
}
