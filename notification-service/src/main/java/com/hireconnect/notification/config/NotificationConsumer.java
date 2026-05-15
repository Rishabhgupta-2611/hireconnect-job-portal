package com.hireconnect.notification.config;

import com.hireconnect.notification.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class NotificationConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificationConsumer.class);

    private final NotificationService notificationService;

    public NotificationConsumer(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = RabbitMQConfig.APPLICATION_QUEUE)
    public void consumeApplicationEvent(
            Map<String, Object> payload,
            @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey
    ) {
        log.info("Received application event [{}]: {}", routingKey, payload);
        notificationService.handleApplicationEvent(payload, routingKey);
    }

    @RabbitListener(queues = RabbitMQConfig.INTERVIEW_QUEUE)
    public void consumeInterviewEvent(
            Map<String, Object> payload,
            @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey
    ) {
        log.info("Received interview event [{}]: {}", routingKey, payload);
        notificationService.handleInterviewEvent(payload, routingKey);
    }

    @RabbitListener(queues = RabbitMQConfig.JOB_QUEUE)
    public void consumeJobEvent(String message) {
        log.info("Received job event: {}", message);
        notificationService.handleJobEvent(message);
    }
}
