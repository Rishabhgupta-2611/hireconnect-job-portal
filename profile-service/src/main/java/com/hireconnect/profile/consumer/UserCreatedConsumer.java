package com.hireconnect.profile.consumer;

import com.hireconnect.profile.config.RabbitMQConfig;
import com.hireconnect.profile.event.UserCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserCreatedConsumer {

    @RabbitListener(queues = RabbitMQConfig.USER_CREATED_QUEUE)
    public void consume(UserCreatedEvent event) {
        log.info(
                "Received UserCreatedEvent for userId={} role={}; profile-service now requires explicit profile creation via POST /api/v1/profiles",
                event.getUserId(),
                event.getRole()
        );
    }
}
