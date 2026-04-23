package com.hireconnect.notification.config;

import com.hireconnect.notification.service.NotificationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class NotificationConsumer {

    private final NotificationService notificationService;

    public NotificationConsumer(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = RabbitMQConfig.APPLICATION_QUEUE)
    public void consumeApplicationEvent(
            Map<String, Object> payload,
            @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey
    ) {
        notificationService.handleApplicationEvent(payload, routingKey);
    }

    @RabbitListener(queues = RabbitMQConfig.INTERVIEW_QUEUE)
    public void consumeInterviewEvent(
            Map<String, Object> payload,
            @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey
    ) {
        notificationService.handleInterviewEvent(payload, routingKey);
    }
}
