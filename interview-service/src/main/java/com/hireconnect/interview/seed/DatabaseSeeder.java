package com.hireconnect.interview.seed;

import com.hireconnect.interview.entity.Interview;
import com.hireconnect.interview.enums.InterviewMode;
import com.hireconnect.interview.enums.InterviewStatus;
import com.hireconnect.interview.repository.InterviewRepository;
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
@ConditionalOnProperty(prefix = "seed.interview", name = "enabled", matchIfMissing = true)
public class DatabaseSeeder implements CommandLineRunner {

    private final InterviewRepository interviewRepository;

    @Override
    public void run(String... args) {
        if (interviewRepository.count() == 0) {
            log.info("Seeding database with sample interviews...");
            seedInterviews();
            log.info("Interview seeding completed!");
        } else {
            log.info("Database already contains interviews, skipping seeding.");
        }
    }

    private void seedInterviews() {
        UUID recruiter1 = UUID.fromString("602933df-bdc5-40e7-b9db-7ced2d14ede1");
        UUID candidate1 = UUID.fromString("802933df-bdc5-40e7-b9db-7ced2d14ede3");
        UUID applicationId1 = UUID.fromString("112933df-bdc5-40e7-b9db-7ced2d14ede1");

        List<Interview> interviews = List.of(
            Interview.builder()
                .interviewId(UUID.fromString("512933df-bdc5-40e7-b9db-7ced2d14ede5"))
                .applicationId(applicationId1)
                .candidateId(candidate1)
                .recruiterId(recruiter1)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .mode(InterviewMode.ONLINE)
                .meetingLink("https://meet.google.com/abc-defg-hij")
                .status(InterviewStatus.SCHEDULED)
                .notes("First round technical interview for Senior Java Developer role.")
                .build()
        );

        interviewRepository.saveAll(interviews);
        log.info("Seeded {} interviews", interviews.size());
    }
}
