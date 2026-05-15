package com.hireconnect.discovery;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

import static org.mockito.Mockito.mockStatic;

class DiscoveryServerApplicationMainTest {

    @Test
    void mainDelegatesToSpringApplication() {
        try (MockedStatic<SpringApplication> springApplication = mockStatic(SpringApplication.class)) {
            DiscoveryServerApplication.main(new String[0]);

            springApplication.verify(() -> SpringApplication.run(DiscoveryServerApplication.class, new String[0]));
        }
    }
}
