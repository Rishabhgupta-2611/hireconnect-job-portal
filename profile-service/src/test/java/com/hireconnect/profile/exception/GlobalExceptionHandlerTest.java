package com.hireconnect.profile.exception;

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
    void handlesProfileNotFound() throws Exception {
        mockMvc.perform(get("/test/profile-not-found").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Profile Not Found"))
                .andExpect(jsonPath("$.message").value("Candidate profile missing"))
                .andExpect(jsonPath("$.path").value("/test/profile-not-found"));
    }

    @Test
    void handlesBadRequest() throws Exception {
        mockMvc.perform(get("/test/bad-request").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Invalid query parameter"))
                .andExpect(jsonPath("$.path").value("/test/bad-request"));
    }

    @Test
    void handlesAccessDenied() throws Exception {
        mockMvc.perform(get("/test/forbidden").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("You don't have permission to access this resource"));
    }

    @Test
    void handlesStorageExceptions() throws Exception {
        mockMvc.perform(get("/test/storage").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("File Storage Error"))
                .andExpect(jsonPath("$.message").value("Resume upload failed"));
    }

    @RestController
    @RequestMapping("/test")
    static class ThrowingController {

        @GetMapping("/profile-not-found")
        String profileNotFound() {
            throw new ProfileNotFoundException("Candidate profile missing");
        }

        @GetMapping("/bad-request")
        String badRequest() {
            throw new IllegalArgumentException("Invalid query parameter");
        }

        @GetMapping("/forbidden")
        String forbidden() {
            throw new AccessDeniedException("Forbidden");
        }

        @GetMapping("/storage")
        String storage() {
            throw new StorageException("Resume upload failed");
        }
    }
}
