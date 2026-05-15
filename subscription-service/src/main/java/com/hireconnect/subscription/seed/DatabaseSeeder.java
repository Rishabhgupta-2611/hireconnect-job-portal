package com.hireconnect.subscription.seed;

import com.hireconnect.subscription.entity.Invoice;
import com.hireconnect.subscription.entity.Subscription;
import com.hireconnect.subscription.enums.PaymentMode;
import com.hireconnect.subscription.enums.PaymentStatus;
import com.hireconnect.subscription.enums.SubscriptionPlan;
import com.hireconnect.subscription.enums.SubscriptionStatus;
import com.hireconnect.subscription.repository.InvoiceRepository;
import com.hireconnect.subscription.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
@Profile({ "local", "dev", "seed" })
@ConditionalOnProperty(prefix = "seed.subscription", name = "enabled", matchIfMissing = true)
public class DatabaseSeeder implements CommandLineRunner {

	private final SubscriptionRepository subscriptionRepository;
	private final InvoiceRepository invoiceRepository;

	@Override
	public void run(String... args) {
		if (subscriptionRepository.count() == 0) {
			log.info("Seeding database with sample subscriptions...");
			seedSubscriptions();
			log.info("Subscription seeding completed!");
		} else {
			log.info("Database already contains subscriptions, skipping seeding.");
		}
	}

	private void seedSubscriptions() {
		UUID recruiter1 = UUID.fromString("602933df-bdc5-40e7-b9db-7ced2d14ede1");
		UUID recruiter2 = UUID.fromString("702933df-bdc5-40e7-b9db-7ced2d14ede2");

		Subscription sub1 = Subscription.builder().recruiterId(recruiter1).plan(SubscriptionPlan.ENTERPRISE)
				.startDate(LocalDate.now().minusDays(10)).endDate(LocalDate.now().plusDays(355))
				.status(SubscriptionStatus.ACTIVE).amountPaid(SubscriptionPlan.ENTERPRISE.getMonthlyPrice()).build();

		Subscription sub2 = Subscription.builder().recruiterId(recruiter2).plan(SubscriptionPlan.PROFESSIONAL)
				.startDate(LocalDate.now().minusDays(5)).endDate(LocalDate.now().plusDays(25))
				.status(SubscriptionStatus.ACTIVE).amountPaid(SubscriptionPlan.PROFESSIONAL.getMonthlyPrice()).build();

		subscriptionRepository.saveAll(List.of(sub1, sub2));

		Invoice inv1 = Invoice.builder().subscriptionId(sub1.getSubscriptionId()).recruiterId(recruiter1)
				.plan(SubscriptionPlan.ENTERPRISE).amount(SubscriptionPlan.ENTERPRISE.getMonthlyPrice())
				.paymentDate(LocalDateTime.now().minusDays(10)).paymentMode(PaymentMode.CARD)
				.paymentStatus(PaymentStatus.COMPLETED)
				.transactionId("TXN-ENT-" + UUID.randomUUID().toString().substring(0, 8)).currency("INR").build();

		Invoice inv2 = Invoice.builder().subscriptionId(sub2.getSubscriptionId()).recruiterId(recruiter2)
				.plan(SubscriptionPlan.PROFESSIONAL).amount(SubscriptionPlan.PROFESSIONAL.getMonthlyPrice())
				.paymentDate(LocalDateTime.now().minusDays(5)).paymentMode(PaymentMode.UPI)
				.paymentStatus(PaymentStatus.COMPLETED)
				.transactionId("TXN-PRO-" + UUID.randomUUID().toString().substring(0, 8)).currency("INR").build();

		invoiceRepository.saveAll(List.of(inv1, inv2));

		log.info("Seeded 2 subscriptions and 2 invoices");
	}
}