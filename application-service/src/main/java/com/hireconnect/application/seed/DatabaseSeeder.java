package com.hireconnect.application.seed;

import com.hireconnect.application.entity.Application;
import com.hireconnect.application.enums.ApplicationStatus;
import com.hireconnect.application.repository.ApplicationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
@Profile({"local", "dev", "seed"})
@ConditionalOnProperty(prefix = "seed.application", name = "enabled", matchIfMissing = true)
public class DatabaseSeeder implements CommandLineRunner {

    private final ApplicationRepository applicationRepository;

    @Override
    public void run(String... args) {
        if (applicationRepository.count() == 0) {
            log.info("Seeding database with sample applications...");
            seedApplications();
            log.info("Application seeding completed!");
        } else {
            log.info("Database already contains applications, skipping seeding.");
        }
    }

    private void seedApplications() {
        UUID recruiter1 = UUID.fromString("602933df-bdc5-40e7-b9db-7ced2d14ede1");
        UUID recruiter2 = UUID.fromString("702933df-bdc5-40e7-b9db-7ced2d14ede2");

        UUID candidate1 = UUID.fromString("802933df-bdc5-40e7-b9db-7ced2d14ede3");
        UUID candidate2 = UUID.fromString("902933df-bdc5-40e7-b9db-7ced2d14ede4");
        UUID candidate3 = UUID.fromString("a02933df-bdc5-40e7-b9db-7ced2d14ede5");

        List<Application> applications = List.of(
            Application.builder()
                .applicationId(UUID.fromString("112933df-bdc5-40e7-b9db-7ced2d14ede1"))
                .jobId(1L)
                .candidateId(candidate1)
                .recruiterId(recruiter1)
                .appliedAt(LocalDateTime.now().minusDays(5))
                .updatedAt(LocalDateTime.now().minusDays(3))
                .status(ApplicationStatus.INTERVIEW_SCHEDULED)
                .coverLetter("I am very interested in this Senior Java Developer role.")
                .resumeUrl("https://storage.hireconnect.com/resumes/" + candidate1 + ".pdf")
                .build(),

            Application.builder()
                .applicationId(UUID.fromString("212933df-bdc5-40e7-b9db-7ced2d14ede2"))
                .jobId(2L)
                .candidateId(candidate2)
                .recruiterId(recruiter1)
                .appliedAt(LocalDateTime.now().minusDays(10))
                .updatedAt(LocalDateTime.now().minusDays(8))
                .status(ApplicationStatus.REJECTED)
                .coverLetter("I have 3 years of React experience.")
                .resumeUrl("https://storage.hireconnect.com/resumes/" + candidate2 + ".pdf")
                .build(),

            Application.builder()
                .applicationId(UUID.fromString("312933df-bdc5-40e7-b9db-7ced2d14ede3"))
                .jobId(3L)
                .candidateId(candidate3)
                .recruiterId(recruiter2)
                .appliedAt(LocalDateTime.now().minusDays(2))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .status(ApplicationStatus.SHORTLISTED)
                .coverLetter("Full stack developer with Python and React.")
                .resumeUrl("https://storage.hireconnect.com/resumes/" + candidate3 + ".pdf")
                .build(),
                
            Application.builder()
                .applicationId(UUID.fromString("412933df-bdc5-40e7-b9db-7ced2d14ede4"))
                .jobId(1L)
                .candidateId(candidate3)
                .recruiterId(recruiter1)
                .appliedAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .status(ApplicationStatus.APPLIED)
                .coverLetter("I would like to apply for the Senior Java role.")
                .resumeUrl("https://storage.hireconnect.com/resumes/" + candidate3 + ".pdf")
                .build()
        );

        applicationRepository.saveAll(applications);
        log.info("Seeded {} applications", applications.size());
    }
}
