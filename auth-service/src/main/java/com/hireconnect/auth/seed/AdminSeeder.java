package com.hireconnect.auth.seed;

import com.hireconnect.auth.entity.Provider;
import com.hireconnect.auth.entity.UserCredential;
import com.hireconnect.auth.entity.UserRole;
import com.hireconnect.auth.repository.AuthRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

@Component
@Profile({"local", "dev"})
@RequiredArgsConstructor
@Slf4j
public class AdminSeeder implements CommandLineRunner {

    private final AuthRepository authRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) throws Exception {
        String adminEmail = "admin@hireconnect.com";
        if (!authRepository.existsByEmail(adminEmail)) {
            UserCredential admin = UserCredential.builder()
                    .id(UUID.randomUUID())
                    .email(adminEmail)
                    .mobileNumber("0000000000")
                    .password(passwordEncoder.encode("Admin@123"))
                    .role(UserRole.ADMIN)
                    .provider(Provider.LOCAL)
                    .createdAt(LocalDateTime.now())
                    .lastLoginAt(LocalDateTime.now())
                    .active(true)
                    .build();
            
            authRepository.save(admin);
            log.info("Safe dev-only Admin seed created successfully with email: {} and password: {}", adminEmail, "Admin@123");
        } else {
            log.info("Admin seed skipped as user {} already exists.", adminEmail);
        }
    }
}
