package com.hireconnect.profile.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireconnect.profile.config.JwtAuthenticationFilter;
import com.hireconnect.profile.config.JwtService;
import com.hireconnect.profile.config.SecurityConfig;
import com.hireconnect.profile.dto.AddressDto;
import com.hireconnect.profile.dto.CandidateProfileRequest;
import com.hireconnect.profile.dto.CandidateProfileResponse;
import com.hireconnect.profile.dto.ProfileBootstrapRequest;
import com.hireconnect.profile.dto.ProfileEnvelopeResponse;
import com.hireconnect.profile.dto.RecruiterProfileResponse;
import com.hireconnect.profile.exception.GlobalExceptionHandler;
import com.hireconnect.profile.service.ProfileService;
import com.hireconnect.profile.util.ResumeParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProfileResource.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=test-secret-key-test-secret-key-12345")
class ProfileResourceTest {

    private static final String JWT_SECRET = "test-secret-key-test-secret-key-12345";


    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ProfileService profileService;

    @MockBean
    private ResumeParser resumeParser;

    @MockBean
    private com.hireconnect.profile.service.FileStorageService fileStorageService;

    @Test
    void createCandidateProfileReturnsCreated() throws Exception {
        UUID userId = UUID.randomUUID();
        CandidateProfileRequest request = CandidateProfileRequest.builder()
                .fullName("Amit Patel")
                .email("amit.patel@email.com")
                .mobile("7654321098")
                .location("Bangalore")
                .bio("Java developer")
                .skills(List.of("Java", "Spring Boot"))
                .experience(5)
                .addresses(List.of(AddressDto.builder()
                        .houseNo("12A")
                        .street("MG Road")
                        .city("Bangalore")
                        .state("Karnataka")
                        .pincode("560001")
                        .build()))
                .build();

        CandidateProfileResponse response = CandidateProfileResponse.builder()
                .profileId(UUID.randomUUID())
                .userId(userId)
                .role("CANDIDATE")
                .fullName(request.getFullName())
                .email(request.getEmail())
                .mobile(request.getMobile())
                .skills(request.getSkills())
                .experience(request.getExperience())
                .addresses(request.getAddresses())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(profileService.createCandidateProfile(eq(userId), any(CandidateProfileRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/profiles/candidates")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(userId, request.getEmail(), "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "http://localhost/api/v1/profiles/candidates/" + userId))
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.skills[0]").value("Java"));
    }

    @Test
    void createOwnRecruiterProfileReturnsCreated() throws Exception {
        UUID userId = UUID.randomUUID();
        ProfileBootstrapRequest request = ProfileBootstrapRequest.builder()
                .fullName("Riya Sharma")
                .email("riya.sharma@hireconnect.com")
                .mobile("9876543210")
                .location("Mumbai")
                .companyName("HireConnect")
                .companySize("201-500")
                .industry("Recruitment")
                .website("https://hireconnect.com")
                .build();

        RecruiterProfileResponse response = RecruiterProfileResponse.builder()
                .profileId(UUID.randomUUID())
                .userId(userId)
                .role("RECRUITER")
                .fullName(request.getFullName())
                .email(request.getEmail())
                .mobile(request.getMobile())
                .companyName(request.getCompanyName())
                .companySize(request.getCompanySize())
                .industry(request.getIndustry())
                .website(request.getWebsite())
                .officeLocation(request.getLocation())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(profileService.createRecruiterProfile(eq(userId), any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/profiles")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(userId, request.getEmail(), "RECRUITER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "http://localhost/api/v1/profiles/recruiters/" + userId))
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.companyName").value("HireConnect"));
    }

    @Test
    void getOwnProfileReturnsCurrentUserProfile() throws Exception {
        UUID userId = UUID.randomUUID();
        ProfileEnvelopeResponse response = ProfileEnvelopeResponse.builder()
                .role("CANDIDATE")
                .candidateProfile(CandidateProfileResponse.builder()
                        .profileId(UUID.randomUUID())
                        .userId(userId)
                        .role("CANDIDATE")
                        .fullName("Neha Gupta")
                        .email("neha.gupta@email.com")
                        .mobile("6543210987")
                        .skills(List.of("React"))
                        .experience(3)
                        .build())
                .build();

        when(profileService.getOwnProfile(userId)).thenReturn(response);

        mockMvc.perform(get("/api/v1/profiles/me")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(userId, "neha.gupta@email.com", "CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CANDIDATE"))
                .andExpect(jsonPath("$.candidateProfile.userId").value(userId.toString()));
    }

    @Test
    void updateOwnCandidateProfileReturnsOk() throws Exception {
        UUID userId = UUID.randomUUID();
        CandidateProfileRequest request = CandidateProfileRequest.builder()
                .fullName("Rahul Verma")
                .email("rahul.verma@email.com")
                .mobile("9210987654")
                .skills(List.of("Docker", "Kubernetes"))
                .experience(6)
                .build();

        CandidateProfileResponse response = CandidateProfileResponse.builder()
                .profileId(UUID.randomUUID())
                .userId(userId)
                .role("CANDIDATE")
                .fullName(request.getFullName())
                .email(request.getEmail())
                .mobile(request.getMobile())
                .skills(request.getSkills())
                .experience(request.getExperience())
                .build();

        when(profileService.updateCandidateProfile(eq(userId), any(CandidateProfileRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/v1/profiles/candidates/{userId}", userId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(userId, request.getEmail(), "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Rahul Verma"));
    }

    @Test
    void updateAnotherUsersCandidateProfileIsForbidden() throws Exception {
        UUID authenticatedUserId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();
        CandidateProfileRequest request = CandidateProfileRequest.builder()
                .fullName("Amit Patel")
                .email("amit.patel@email.com")
                .mobile("7654321098")
                .build();

        mockMvc.perform(put("/api/v1/profiles/candidates/{userId}", targetUserId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(authenticatedUserId, "amit.patel@email.com", "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(profileService);
    }

    @Test
    void deleteAnotherUsersCandidateProfileIsForbidden() throws Exception {
        UUID authenticatedUserId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        mockMvc.perform(delete("/api/v1/profiles/candidates/{userId}", targetUserId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(authenticatedUserId, "amit.patel@email.com", "CANDIDATE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(profileService);
    }

    @Test
    void createCandidateProfileWithMismatchedEmailReturnsForbidden() throws Exception {
        UUID userId = UUID.randomUUID();
        CandidateProfileRequest request = CandidateProfileRequest.builder()
                .fullName("Amit Patel")
                .email("different@email.com")
                .mobile("7654321098")
                .build();

        mockMvc.perform(post("/api/v1/profiles/candidates")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(userId, "amit.patel@email.com", "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(profileService);
    }

    @Test
    void createCandidateProfileWithInvalidPayloadReturnsBadRequest() throws Exception {
        UUID userId = UUID.randomUUID();
        CandidateProfileRequest request = CandidateProfileRequest.builder()
                .fullName("")
                .email("invalid")
                .mobile("123")
                .build();

        mockMvc.perform(post("/api/v1/profiles/candidates")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(userId, "invalid@email.com", "CANDIDATE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation Failed"));
    }

    @Test
    void parseResumeWithoutFileReturnsBadRequest() throws Exception {
        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/profiles/resume/parse")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(userId, "candidate@email.com", "CANDIDATE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Resume file is required"));
    }

    @Test
    void unauthenticatedSavedJobsRequestReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/profiles/saved-jobs"))
                .andExpect(status().isForbidden());
    }

    private String bearerToken(UUID userId, String email, String role) {
        SecretKey key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        return "Bearer " + Jwts.builder()
                .setSubject(email)
                .claim("userId", userId.toString())
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
}
