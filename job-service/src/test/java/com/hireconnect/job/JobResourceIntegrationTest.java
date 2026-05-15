package com.hireconnect.job;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireconnect.job.client.SubscriptionServiceClient;
import com.hireconnect.job.dto.SubscriptionLimitResponse;
import com.hireconnect.job.entity.Job;
import com.hireconnect.job.enums.JobStatus;
import com.hireconnect.job.enums.JobType;
import com.hireconnect.job.repository.JobRepository;
import com.hireconnect.job.repository.JobSearchRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JobResourceIntegrationTest {

    private static final String TEST_SECRET = "test-jwt-signing-key-test-jwt-signing-key-12345";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JobRepository jobRepository;

    @MockBean
    private JobSearchRepository jobSearchRepository;

    @MockBean
    private RabbitTemplate rabbitTemplate;

    @MockBean
    private ElasticsearchOperations elasticsearchOperations;

    @MockBean
    private SubscriptionServiceClient subscriptionServiceClient;

    @BeforeEach
    void setUp() {
        jobRepository.deleteAll();

        // Default: allow job creation for all subscription checks
        when(subscriptionServiceClient.getSubscriptionLimits(any(UUID.class)))
                .thenReturn(SubscriptionLimitResponse.builder()
                        .plan("FREE")
                        .status("ACTIVE")
                        .jobPostingLimit(3)
                        .unlimitedJobPosting(false)
                        .canPostJob(true)
                        .build());
    }

    @Test
    void createJobTest() throws Exception {
        UUID recruiterId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/jobs")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validJobRequest())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/jobs/")))
                .andExpect(jsonPath("$.title").value("Senior Java Developer"))
                .andExpect(jsonPath("$.salaryMin").value(1200000.0))
                .andExpect(jsonPath("$.postedBy").value(recruiterId.toString()))
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void getJobTest() throws Exception {
        Job savedJob = jobRepository.save(job(UUID.randomUUID(), "Senior Java Developer", "TECHNOLOGY", "Bangalore", JobStatus.OPEN));

        mockMvc.perform(get("/api/v1/jobs/{jobId}", savedJob.getJobId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").value(savedJob.getJobId()))
                .andExpect(jsonPath("$.title").value("Senior Java Developer"));
    }

    @Test
    void updateOwnRecruiterJobTest() throws Exception {
        UUID recruiterId = UUID.randomUUID();
        Job savedJob = jobRepository.save(job(recruiterId, "Senior Java Developer", "TECHNOLOGY", "Bangalore", JobStatus.OPEN));

        Map<String, Object> request = new HashMap<>(validJobRequest());
        request.put("title", "Principal Java Developer");
        request.put("company", "HireConnect Labs");

        mockMvc.perform(put("/api/v1/jobs/{jobId}", savedJob.getJobId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(recruiterId, "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Principal Java Developer"))
                .andExpect(jsonPath("$.company").value("HireConnect Labs"));
    }

    @Test
    void denyUpdateDeleteForAnotherRecruiter() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID anotherRecruiterId = UUID.randomUUID();
        Job savedJob = jobRepository.save(job(ownerId, "Senior Java Developer", "TECHNOLOGY", "Bangalore", JobStatus.OPEN));

        Map<String, Object> request = new HashMap<>(validJobRequest());
        request.put("title", "Unauthorized Update");

        mockMvc.perform(put("/api/v1/jobs/{jobId}", savedJob.getJobId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(anotherRecruiterId, "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/jobs/{jobId}", savedJob.getJobId())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(anotherRecruiterId, "RECRUITER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void searchFilterTest() throws Exception {
        jobRepository.save(job(UUID.randomUUID(), "Senior Java Developer", "TECHNOLOGY", "Bangalore", JobStatus.OPEN));
        jobRepository.save(job(UUID.randomUUID(), "UX Designer", "DESIGN", "Mumbai", JobStatus.OPEN));
        jobRepository.save(job(UUID.randomUUID(), "Backend Engineer", "TECHNOLOGY", "Bangalore", JobStatus.CLOSED));

        mockMvc.perform(get("/api/v1/jobs")
                        .param("category", "technology")
                        .param("location", "bangalore")
                        .param("salaryMin", "1000000")
                        .param("salaryMax", "2500000")
                        .param("experienceRequired", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Senior Java Developer"))
                .andExpect(jsonPath("$.content[0].status").value("OPEN"));
    }

    @Test
    void actuatorHealthEndpointsArePublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    private Map<String, Object> validJobRequest() {
        return Map.of(
                "title", "Senior Java Developer",
                "category", "TECHNOLOGY",
                "type", "FULL_TIME",
                "location", "Bangalore",
                "salaryMin", 1200000.0,
                "salaryMax", 2400000.0,
                "skills", List.of("Java", "Spring Boot", "Microservices"),
                "experienceRequired", 4,
                "description", "Build and maintain scalable Spring Boot microservices for HireConnect."
        );
    }

    private Job job(UUID recruiterId, String title, String category, String location, JobStatus status) {
        return Job.builder()
                .title(title)
                .category(category)
                .type(JobType.FULL_TIME)
                .location(location)
                .minSalary(1200000.0)
                .maxSalary(2400000.0)
                .description("Build and maintain scalable Spring Boot microservices for HireConnect.")
                .skills(List.of("Java", "Spring Boot"))
                .experienceRequired(4)
                .postedBy(recruiterId)
                .status(status)
                .postedAt(LocalDateTime.now())
                .viewCount(0L)
                .build();
    }

    private String bearerToken(UUID userId, String role) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        return "Bearer " + Jwts.builder()
                .setSubject("recruiter@hireconnect.com")
                .claim("userId", userId.toString())
                .claim("role", role)
                .setIssuedAt(new java.util.Date())
                .setExpiration(new java.util.Date(System.currentTimeMillis() + 3600000))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
}
