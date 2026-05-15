package com.hireconnect.auth.seed;

import com.hireconnect.auth.config.JwtService;
import com.hireconnect.auth.entity.Provider;
import com.hireconnect.auth.entity.UserCredential;
import com.hireconnect.auth.entity.UserRole;
import com.hireconnect.auth.repository.AuthRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Configuration
@RequiredArgsConstructor
@Profile({"local", "dev", "seed"})
@ConditionalOnProperty(prefix = "seed.data", name = "enabled", matchIfMissing = true)
public class DataSeeder {

    private final AuthRepository authRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Value("${seed.force:false}")
    private boolean forceSeed;

    @Value("${seed.demo-password:Pass@123}")
    private String demoPassword;

    @Bean
    public CommandLineRunner seedData() {
        return args -> {
            log.info(" Starting auth data seeding...");

            try {
                if (forceSeed) {
                    log.info("Force seed enabled - clearing existing data...");
                    // Note: This only clears auth-service users. Profiles and jobs might be orphaned.
                    // authRepository.deleteAll(); // Prefer keeping it manual for safety.
                }

                if (authRepository.count() <= 1) { // 1 is Admin
                    seedCandidates();
                    seedRecruiters();
                    log.info("Auth Data seeding completed successfully!");
                } else {
                    log.info("Auth Database already contains data, skipping seeding.");
                }
            } catch (Exception e) {
                log.error("Error during auth data seeding: {}", e.getMessage(), e);
            }
        };
    }

    private void seedCandidates() {
        log.info("Creating candidate users...");

        // These UUIDs match the profile seeders
        List<Map<String, Object>> candidates = Arrays.asList(
            createCandidateWithId("amit.patel@email.com", "Amit Patel", "7654321098", 
                UUID.fromString("802933df-bdc5-40e7-b9db-7ced2d14ede3")),
            createCandidateWithId("neha.gupta@email.com", "Neha Gupta", "6543210987",
                UUID.fromString("902933df-bdc5-40e7-b9db-7ced2d14ede4")),
            createCandidateWithId("vikram.singh@email.com", "Vikram Singh", "9532109876",
                UUID.fromString("a02933df-bdc5-40e7-b9db-7ced2d14ede5")),
            createCandidateWithId("ananya.reddy@email.com", "Ananya Reddy", "9321098765",
                UUID.fromString("b02933df-bdc5-40e7-b9db-7ced2d14ede6")),
            createCandidateWithId("rahul.verma@email.com", "Rahul Verma", "9210987654",
                UUID.fromString("c02933df-bdc5-40e7-b9db-7ced2d14ede7"))
        );

        for (Map<String, Object> candidate : candidates) {
            createUserWithId(
                (UUID) candidate.get("id"),
                (String) candidate.get("email"), 
                (String) candidate.get("name"),
                (String) candidate.get("mobile"), 
                UserRole.CANDIDATE);
        }
    }

    private Map<String, Object> createCandidateWithId(String email, String name, String mobile, UUID id) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", id);
        map.put("email", email);
        map.put("name", name);
        map.put("mobile", mobile);
        return map;
    }

    private void seedRecruiters() {
        log.info("Creating recruiter users with companies...");

        // These UUIDs match the profile seeders and job seeders
        List<Map<String, Object>> recruiters = Arrays.asList(
            createRecruiterWithId("rajesh.kumar@techsolutions.com", "Rajesh Kumar", "9876543210", "Tech Solutions Inc.", 
                UUID.fromString("602933df-bdc5-40e7-b9db-7ced2d14ede1")),
            createRecruiterWithId("priya.sharma@innovationlabs.com", "Priya Sharma", "8765432109", "Innovation Labs",
                UUID.fromString("702933df-bdc5-40e7-b9db-7ced2d14ede2"))
        );

        for (Map<String, Object> recruiter : recruiters) {
            createUserWithId(
                (UUID) recruiter.get("id"),
                (String) recruiter.get("email"), 
                (String) recruiter.get("name"),
                (String) recruiter.get("mobile"), 
                UserRole.RECRUITER);
        }
    }

    private Map<String, Object> createRecruiterWithId(String email, String name, String mobile, String company, UUID id) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", id);
        map.put("email", email);
        map.put("name", name);
        map.put("mobile", mobile);
        map.put("company", company);
        return map;
    }

    private UserCredential createUserWithId(UUID id, String email, String name, String mobile, UserRole role) {
        try {
            if (authRepository.existsByEmail(email)) {
                return authRepository.findByEmail(email).orElse(null);
            }

            UserCredential user = UserCredential.builder()
                    .id(id)
                    .email(email)
                    .password(passwordEncoder.encode(resolveDemoPassword()))
                    .role(role)
                    .provider(Provider.LOCAL)
                    .createdAt(LocalDateTime.now())
                    .lastLoginAt(LocalDateTime.now())
                    .active(true)
                    .build();

            user = authRepository.save(user);
            log.info("✓ Created user: {} ({})", email, role);
            
            return user;
        } catch (Exception e) {
            log.error("Failed to create user {}: {}", email, e.getMessage());
            return null;
        }
    }

    private String resolveDemoPassword() {
        if (demoPassword == null || demoPassword.isBlank()) {
            return "Pass@123";
        }
        return demoPassword;
    }
}
