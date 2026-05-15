package com.hireconnect.analytics;

import com.hireconnect.analytics.client.ApplicationServiceClient;
import com.hireconnect.analytics.client.JobServiceClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {
		"jwt.secret=6uL8vN4qR2xT9mK5pC7wD1fH3sA0yB8eJ4rZ6tV2nM9qP5kL7cX1dF3hG8sW0y",
		"eureka.client.enabled=false"
})
class AnalyticsServiceApplicationTests {

	@MockitoBean
	JobServiceClient jobServiceClient;

	@MockitoBean
	ApplicationServiceClient applicationServiceClient;

	@Test
	void contextLoads() {
	}

}
