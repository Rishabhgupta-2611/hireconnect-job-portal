package com.hireconnect.subscription.repository;

import com.hireconnect.subscription.entity.Subscription;
import com.hireconnect.subscription.enums.SubscriptionPlan;
import com.hireconnect.subscription.enums.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubscriptionRepository extends JpaRepository<Subscription, Integer> {

    List<Subscription> findAllByRecruiterIdOrderByStartDateDescSubscriptionIdDesc(UUID recruiterId);

    List<Subscription> findAllByStatusOrderByStartDateDescSubscriptionIdDesc(SubscriptionStatus status);

    List<Subscription> findAllByRecruiterIdAndStatusOrderByStartDateDescSubscriptionIdDesc(
            UUID recruiterId,
            SubscriptionStatus status
    );

    Optional<Subscription> findTopByRecruiterIdOrderByStartDateDescSubscriptionIdDesc(
            UUID recruiterId
    );

    long countByPlan(SubscriptionPlan plan);
}
