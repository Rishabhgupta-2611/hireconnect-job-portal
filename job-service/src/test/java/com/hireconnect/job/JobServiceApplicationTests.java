package com.hireconnect.job;

import com.hireconnect.job.client.SubscriptionServiceClient;
import com.hireconnect.job.repository.JobSearchRepository;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class JobServiceApplicationTests {

    @MockBean
    private JobSearchRepository jobSearchRepository;

    @MockBean
    private RabbitTemplate rabbitTemplate;

    @MockBean
    private ElasticsearchOperations elasticsearchOperations;

    @MockBean
    private SubscriptionServiceClient subscriptionServiceClient;

    @Test
    void contextLoads() {
    }
}

