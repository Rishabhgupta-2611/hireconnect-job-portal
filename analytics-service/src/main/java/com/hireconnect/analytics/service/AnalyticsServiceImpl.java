package com.hireconnect.analytics.service;

import com.hireconnect.analytics.client.ApplicationServiceClient;
import com.hireconnect.analytics.client.JobServiceClient;
import com.hireconnect.analytics.client.dto.ApplicationClientResponse;
import com.hireconnect.analytics.client.dto.JobClientResponse;
import com.hireconnect.analytics.config.AuthenticatedUser;
import com.hireconnect.analytics.dto.AnalyticsFilterRequest;
import com.hireconnect.analytics.dto.AnalyticsSummary;
import com.hireconnect.analytics.dto.JobAnalyticsResponse;
import com.hireconnect.analytics.model.ApplicationStatusValue;
import com.hireconnect.analytics.model.JobStatusValue;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnalyticsServiceImpl implements AnalyticsService {

    private static final String RECRUITER_ROLE = "RECRUITER";
    private static final String ADMIN_ROLE = "ADMIN";

    private final JobServiceClient jobServiceClient;
    private final ApplicationServiceClient applicationServiceClient;

    @Override
    public AnalyticsSummary getRecruiterSummary(
            AuthenticatedUser currentUser,
            UUID recruiterId,
            AnalyticsFilterRequest filterRequest
    ) {
        ensureRecruiter(currentUser);
        assertOwnRecruiter(currentUser, recruiterId);

        List<JobClientResponse> recruiterJobs = jobServiceClient.getJobsByRecruiter(recruiterId, null);

        List<ApplicationClientResponse> applications = recruiterJobs.stream()
                .map(JobClientResponse::getJobId)
                .map(applicationServiceClient::getApplicationsByJob)
                .flatMap(List::stream)
                .filter(application -> filterRequest.includes(application.getAppliedAt()))
                .toList();

        Map<ApplicationStatusValue, Long> statusCounts = countApplicationsByStatus(applications);
        long totalViews = recruiterJobs.stream()
                .map(JobClientResponse::getViewCount)
                .filter(viewCount -> viewCount != null && viewCount > 0)
                .mapToLong(Long::longValue)
                .sum();

        return AnalyticsSummary.builder()
                .recruiterId(recruiterId)
                .totalJobs((long) recruiterJobs.size())
                .openJobs(countJobsByStatus(recruiterJobs, JobStatusValue.OPEN))
                .closedJobs(countJobsByStatus(recruiterJobs, JobStatusValue.CLOSED))
                .pausedJobs(countJobsByStatus(recruiterJobs, JobStatusValue.PAUSED))
                .totalApplications((long) applications.size())
                .appliedCount(statusCounts.get(ApplicationStatusValue.APPLIED))
                .shortlistedCount(statusCounts.get(ApplicationStatusValue.SHORTLISTED))
                .interviewScheduledCount(statusCounts.get(ApplicationStatusValue.INTERVIEW_SCHEDULED))
                .offeredCount(statusCounts.get(ApplicationStatusValue.OFFERED))
                .rejectedCount(statusCounts.get(ApplicationStatusValue.REJECTED))
                .withdrawnCount(statusCounts.get(ApplicationStatusValue.WITHDRAWN))
                .avgTimeToHireDays(calculateAverageTimeToHire(applications))
                .viewToApplyRatio(calculateViewToApplyRatio(applications.size(), totalViews))
                .topJobCategories(groupCategories(recruiterJobs))
                .from(filterRequest.getFrom())
                .to(filterRequest.getTo())
                .generatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    public JobAnalyticsResponse getJobAnalytics(
            AuthenticatedUser currentUser,
            Long jobId,
            AnalyticsFilterRequest filterRequest
    ) {
        ensureRecruiter(currentUser);

        JobClientResponse job = jobServiceClient.getJobById(jobId);
        if (job.getPostedBy() == null || !job.getPostedBy().equals(currentUser.userId())) {
            throw new AccessDeniedException("You can access analytics only for your own jobs");
        }

        List<ApplicationClientResponse> applications = applicationServiceClient.getApplicationsByJob(jobId)
                .stream()
                .filter(application -> filterRequest.includes(application.getAppliedAt()))
                .toList();

        Map<ApplicationStatusValue, Long> statusCounts = countApplicationsByStatus(applications);
        long viewCount = job.getViewCount() == null ? 0L : job.getViewCount();

        return JobAnalyticsResponse.builder()
                .jobId(job.getJobId())
                .title(job.getTitle())
                .category(job.getCategory())
                .status(job.getStatus())
                .viewCount(viewCount)
                .totalApplications((long) applications.size())
                .appliedCount(statusCounts.get(ApplicationStatusValue.APPLIED))
                .shortlistedCount(statusCounts.get(ApplicationStatusValue.SHORTLISTED))
                .interviewScheduledCount(statusCounts.get(ApplicationStatusValue.INTERVIEW_SCHEDULED))
                .offeredCount(statusCounts.get(ApplicationStatusValue.OFFERED))
                .rejectedCount(statusCounts.get(ApplicationStatusValue.REJECTED))
                .withdrawnCount(statusCounts.get(ApplicationStatusValue.WITHDRAWN))
                .avgTimeToHireDays(calculateAverageTimeToHire(applications))
                .viewToApplyRatio(calculateViewToApplyRatio(applications.size(), viewCount))
                .from(filterRequest.getFrom())
                .to(filterRequest.getTo())
                .generatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    public AnalyticsSummary getPlatformSummary(AuthenticatedUser currentUser) {
        ensureAdmin(currentUser);

        Map<String, Long> topCategories = normalizeCategoryOrdering(jobServiceClient.getTopCategories());
        List<JobClientResponse> openJobs = jobServiceClient.getOpenJobs();
        List<ApplicationClientResponse> applications = applicationServiceClient.getAllApplications();
        Map<ApplicationStatusValue, Long> statusCounts = countApplicationsByStatus(applications);

        long totalJobs = topCategories.values().stream()
                .mapToLong(Long::longValue)
                .sum();

        Map<Long, JobClientResponse> openJobsById = openJobs.stream()
                .collect(Collectors.toMap(JobClientResponse::getJobId, job -> job, (left, right) -> left, LinkedHashMap::new));

        long openJobViews = openJobsById.values().stream()
                .map(JobClientResponse::getViewCount)
                .filter(viewCount -> viewCount != null && viewCount > 0)
                .mapToLong(Long::longValue)
                .sum();

        long openJobApplications = applications.stream()
                .filter(application -> openJobsById.containsKey(application.getJobId()))
                .count();

        return AnalyticsSummary.builder()
                .totalJobs(totalJobs)
                .openJobs((long) openJobs.size())
                .totalApplications((long) applications.size())
                .appliedCount(statusCounts.get(ApplicationStatusValue.APPLIED))
                .shortlistedCount(statusCounts.get(ApplicationStatusValue.SHORTLISTED))
                .interviewScheduledCount(statusCounts.get(ApplicationStatusValue.INTERVIEW_SCHEDULED))
                .offeredCount(statusCounts.get(ApplicationStatusValue.OFFERED))
                .rejectedCount(statusCounts.get(ApplicationStatusValue.REJECTED))
                .withdrawnCount(statusCounts.get(ApplicationStatusValue.WITHDRAWN))
                .avgTimeToHireDays(calculateAverageTimeToHire(applications))
                .viewToApplyRatio(calculateViewToApplyRatio(openJobApplications, openJobViews))
                .topJobCategories(topCategories)
                .generatedAt(LocalDateTime.now())
                .build();
    }

    private Map<ApplicationStatusValue, Long> countApplicationsByStatus(List<ApplicationClientResponse> applications) {
        Map<ApplicationStatusValue, Long> counts = new EnumMap<>(ApplicationStatusValue.class);

        for (ApplicationStatusValue status : ApplicationStatusValue.values()) {
            counts.put(status, 0L);
        }

        applications.stream()
                .map(ApplicationClientResponse::getStatus)
                .filter(status -> status != null)
                .forEach(status -> counts.computeIfPresent(status, (key, value) -> value + 1));

        return counts;
    }

    private long countJobsByStatus(List<JobClientResponse> jobs, JobStatusValue status) {
        return jobs.stream()
                .map(JobClientResponse::getStatus)
                .filter(status::equals)
                .count();
    }

    private Map<String, Long> groupCategories(List<JobClientResponse> jobs) {
        return jobs.stream()
                .map(JobClientResponse::getCategory)
                .filter(category -> category != null && !category.isBlank())
                .collect(Collectors.groupingBy(
                        String::trim,
                        LinkedHashMap::new,
                        Collectors.counting()
                ))
                .entrySet()
                .stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (left, right) -> left,
                        LinkedHashMap::new
                ));
    }

    private Map<String, Long> normalizeCategoryOrdering(Map<String, Long> categories) {
        if (categories == null || categories.isEmpty()) {
            return Map.of();
        }

        return categories.entrySet().stream()
                .filter(entry -> entry.getKey() != null && !entry.getKey().isBlank())
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (left, right) -> left,
                        LinkedHashMap::new
                ));
    }

    private Double calculateAverageTimeToHire(List<ApplicationClientResponse> applications) {
        List<Double> offeredDurations = applications.stream()
                .filter(application -> application.getStatus() == ApplicationStatusValue.OFFERED)
                .map(this::calculateTimeToHireDays)
                .filter(value -> value > 0)
                .toList();

        if (offeredDurations.isEmpty()) {
            return 0.0;
        }

        double average = offeredDurations.stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0.0);

        return roundToTwoDecimals(average);
    }

    private double calculateTimeToHireDays(ApplicationClientResponse application) {
        if (application.getAppliedAt() == null || application.getUpdatedAt() == null) {
            return 0.0;
        }

        Duration duration = Duration.between(application.getAppliedAt(), application.getUpdatedAt());
        if (duration.isNegative() || duration.isZero()) {
            return 0.0;
        }

        return duration.toSeconds() / 86_400.0;
    }

    private Double calculateViewToApplyRatio(long applications, long views) {
        if (applications <= 0 || views <= 0) {
            return 0.0;
        }
        return roundToTwoDecimals((double) applications / views);
    }

    private double roundToTwoDecimals(double value) {
        return BigDecimal.valueOf(value)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private void ensureRecruiter(AuthenticatedUser currentUser) {
        if (currentUser == null || !RECRUITER_ROLE.equalsIgnoreCase(currentUser.role())) {
            throw new AccessDeniedException("Recruiter role is required for this analytics view");
        }
    }

    private void ensureAdmin(AuthenticatedUser currentUser) {
        if (currentUser == null || !ADMIN_ROLE.equalsIgnoreCase(currentUser.role())) {
            throw new AccessDeniedException("Admin role is required for this analytics view");
        }
    }

    private void assertOwnRecruiter(AuthenticatedUser currentUser, UUID recruiterId) {
        if (!currentUser.userId().equals(recruiterId)) {
            throw new AccessDeniedException("You can access only your own recruiter analytics");
        }
    }
}
