package com.hireconnect.notification.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // ── Queue names ────────────────────────────────────────────────────────
    public static final String APPLICATION_QUEUE = "application.notification.queue";
    public static final String INTERVIEW_QUEUE = "interview.notification.queue";
    public static final String JOB_QUEUE = "job-notification-queue";

    // ── Exchange names (must match producing services) ─────────────────────
    public static final String NOTIFICATION_EXCHANGE = "notification.exchange";

    // ── Queues ──────────────────────────────────────────────────────────────

    @Bean
    public Queue applicationQueue() {
        return new Queue(APPLICATION_QUEUE, true);
    }

    @Bean
    public Queue interviewQueue() {
        return new Queue(INTERVIEW_QUEUE, true);
    }

    @Bean
    public Queue jobQueue() {
        return new Queue(JOB_QUEUE, true);
    }

    // ── Exchanges ──────────────────────────────────────────────────────────

    @Bean
    public TopicExchange notificationExchange() {
        return new TopicExchange(NOTIFICATION_EXCHANGE, true, false);
    }

    // ── Bindings ───────────────────────────────────────────────────────────
    // Application-service publishes to notification.exchange with routing keys:
    //   application.submitted, application.status.updated, application.withdrawn

    @Bean
    public Binding applicationSubmittedBinding() {
        return BindingBuilder.bind(applicationQueue())
                .to(notificationExchange())
                .with("application.submitted");
    }

    @Bean
    public Binding applicationStatusBinding() {
        return BindingBuilder.bind(applicationQueue())
                .to(notificationExchange())
                .with("application.status.updated");
    }

    @Bean
    public Binding applicationWithdrawnBinding() {
        return BindingBuilder.bind(applicationQueue())
                .to(notificationExchange())
                .with("application.withdrawn");
    }

    // Interview-service publishes to notification.exchange with routing keys:
    //   interview.scheduled, interview.confirmed, interview.rescheduled,
    //   interview.cancelled, interview.completed, interview.feedback.updated

    @Bean
    public Binding interviewBinding() {
        return BindingBuilder.bind(interviewQueue())
                .to(notificationExchange())
                .with("interview.#");
    }

    // Job-service publishes directly to the job-notification-queue (no exchange/routing key).
    // No binding needed — the queue is consumed directly.

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
