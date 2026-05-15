package com.hireconnect.subscription.repository;

import com.hireconnect.subscription.entity.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvoiceRepository extends JpaRepository<Invoice, Integer> {

    List<Invoice> findAllBySubscriptionIdOrderByPaymentDateDescInvoiceIdDesc(Integer subscriptionId);

    List<Invoice> findAllByRecruiterIdOrderByPaymentDateDescInvoiceIdDesc(UUID recruiterId);

    Optional<Invoice> findTopByRecruiterIdOrderByPaymentDateDescInvoiceIdDesc(UUID recruiterId);

    List<Invoice> findAllByOrderByPaymentDateDescInvoiceIdDesc();
}
