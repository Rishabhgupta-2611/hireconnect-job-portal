package com.hireconnect.profile.consumer;

import com.hireconnect.profile.event.UserCreatedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class UserCreatedConsumerTest {

    private final UserCreatedConsumer consumer = new UserCreatedConsumer();

    @Test
    void consumeLogsIncomingUserCreatedEvent(CapturedOutput output) {
        UUID userId = UUID.randomUUID();

        consumer.consume(UserCreatedEvent.builder()
                .userId(userId)
                .email("candidate@hireconnect.com")
                .role("CANDIDATE")
                .mobileNumber("9876543210")
                .build());

        assertThat(output.getOut())
                .contains("Received UserCreatedEvent")
                .contains(userId.toString())
                .contains("CANDIDATE");
    }
}
