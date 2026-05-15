package com.hireconnect.subscription.repository;

import com.hireconnect.subscription.entity.Invoice;
import com.hireconnect.subscription.entity.Subscription;
import com.hireconnect.subscription.enums.PaymentMode;
import com.hireconnect.subscription.enums.PaymentStatus;
import com.hireconnect.subscription.enums.SubscriptionPlan;
import com.hireconnect.subscription.enums.SubscriptionStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class SubscriptionRepositoryTest {

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Test
    void findsRecruiterSubscriptionsInDescendingOrder() {
        UUID recruiterId = UUID.randomUUID();

        subscriptionRepository.save(subscription(recruiterId, SubscriptionPlan.FREE, LocalDate.now().minusMonths(3)));
        Subscription newer = subscriptionRepository.save(
                subscription(recruiterId, SubscriptionPlan.PROFESSIONAL, LocalDate.now().minusMonths(1))
        );

        List<Subscription> subscriptions =
                subscriptionRepository.findAllByRecruiterIdOrderByStartDateDescSubscriptionIdDesc(recruiterId);

        assertThat(subscriptions).extracting(Subscription::getSubscriptionId).containsExactly(newer.getSubscriptionId(), 1);
    }

    @Test
    void findsActiveSubscriptionsAndInvoicesUsingRepositoryQueries() {
        UUID recruiterId = UUID.randomUUID();
        Subscription active = subscriptionRepository.save(
                subscription(recruiterId, SubscriptionPlan.PROFESSIONAL, LocalDate.now().minusDays(5))
        );
        subscriptionRepository.save(
                Subscription.builder()
                        .recruiterId(recruiterId)
                        .plan(SubscriptionPlan.FREE)
                        .startDate(LocalDate.now().minusMonths(2))
                        .endDate(LocalDate.now().minusMonths(1))
                        .status(SubscriptionStatus.CANCELLED)
                        .amountPaid(BigDecimal.ZERO)
                        .build()
        );

        invoiceRepository.save(invoice(active, recruiterId, LocalDateTime.now().minusDays(1)));
        Invoice latestInvoice = invoiceRepository.save(invoice(active, recruiterId, LocalDateTime.now()));

        assertThat(subscriptionRepository.findAllByRecruiterIdAndStatusOrderByStartDateDescSubscriptionIdDesc(
                recruiterId,
                SubscriptionStatus.ACTIVE
        )).singleElement().extracting(Subscription::getPlan).isEqualTo(SubscriptionPlan.PROFESSIONAL);

        assertThat(subscriptionRepository.countByPlan(SubscriptionPlan.PROFESSIONAL)).isEqualTo(1);
        assertThat(invoiceRepository.findTopByRecruiterIdOrderByPaymentDateDescInvoiceIdDesc(recruiterId))
                .contains(latestInvoice);
    }

    private Subscription subscription(UUID recruiterId, SubscriptionPlan plan, LocalDate startDate) {
        return Subscription.builder()
                .recruiterId(recruiterId)
                .plan(plan)
                .startDate(startDate)
                .endDate(startDate.plusMonths(1))
                .status(SubscriptionStatus.ACTIVE)
                .amountPaid(plan.getMonthlyPrice())
                .build();
    }

    private Invoice invoice(Subscription subscription, UUID recruiterId, LocalDateTime paymentDate) {
        return Invoice.builder()
                .subscriptionId(subscription.getSubscriptionId())
                .recruiterId(recruiterId)
                .plan(subscription.getPlan())
                .amount(subscription.getAmountPaid())
                .paymentDate(paymentDate)
                .paymentMode(PaymentMode.CARD)
                .paymentStatus(PaymentStatus.COMPLETED)
                .transactionId("TXN-" + UUID.randomUUID())
                .currency("INR")
                .build();
    }
}
