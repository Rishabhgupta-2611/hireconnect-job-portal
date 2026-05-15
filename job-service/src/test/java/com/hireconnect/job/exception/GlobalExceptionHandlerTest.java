package com.hireconnect.job.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void handlesJobNotFound() throws Exception {
        mockMvc.perform(get("/test/job-not-found").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Job Not Found"))
                .andExpect(jsonPath("$.detail").value("Job 42 missing"))
                .andExpect(jsonPath("$.path").value("/test/job-not-found"));
    }

    @Test
    void handlesIllegalStatusTransition() throws Exception {
        mockMvc.perform(get("/test/illegal-transition").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Invalid Status Transition"))
                .andExpect(jsonPath("$.detail").value("Cannot move from CLOSED to OPEN"));
    }

    @Test
    void handlesDownstreamServiceFailures() throws Exception {
        mockMvc.perform(get("/test/downstream").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("Service Unavailable"))
                .andExpect(jsonPath("$.detail").value("Subscription service unavailable"));
    }

    @Test
    void handlesAccessDenied() throws Exception {
        mockMvc.perform(get("/test/forbidden").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.detail").value("Recruiter cannot access this resource"));
    }

    @RestController
    @RequestMapping("/test")
    static class ThrowingController {

        @GetMapping("/job-not-found")
        String jobNotFound() {
            throw new JobNotFoundException("Job 42 missing");
        }

        @GetMapping("/illegal-transition")
        String illegalTransition() {
            throw new IllegalStatusTransitionException("Cannot move from CLOSED to OPEN");
        }

        @GetMapping("/downstream")
        String downstream() {
            throw new DownstreamServiceException("Subscription service unavailable");
        }

        @GetMapping("/forbidden")
        String forbidden() {
            throw new AccessDeniedException("Recruiter cannot access this resource");
        }
    }
}
