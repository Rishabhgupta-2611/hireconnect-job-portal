package com.hireconnect.web.controller;

import com.hireconnect.web.dto.ApplicationDto;
import com.hireconnect.web.dto.InterviewDto;
import com.hireconnect.web.dto.JobDto;
import com.hireconnect.web.dto.ProfileDto;
import com.hireconnect.web.dto.SubscriptionDto;
import com.hireconnect.web.dto.SubscriptionRequestDto;
import com.hireconnect.web.enums.ApplicationStatus;
import com.hireconnect.web.enums.JobStatus;
import com.hireconnect.web.enums.JobType;
import com.hireconnect.web.enums.PaymentMethod;
import com.hireconnect.web.enums.SubscriptionPlan;
import com.hireconnect.web.service.AnalyticsService;
import com.hireconnect.web.service.ApplicationService;
import com.hireconnect.web.service.InterviewService;
import com.hireconnect.web.service.JobService;
import com.hireconnect.web.service.ProfileService;
import com.hireconnect.web.service.SubscriptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Controller
@RequiredArgsConstructor
@RequestMapping("/recruiter")
public class RecruiterController {

    private final ProfileService profileService;
    private final JobService jobService;
    private final ApplicationService applicationService;
    private final InterviewService interviewService;
    private final AnalyticsService analyticsService;
    private final SubscriptionService subscriptionService;

    @GetMapping("/dashboard")
    public String recruiterDashboard(Model model) {
        ProfileDto profile = profileService.getCurrentProfile();
        List<JobDto> jobs = jobService.getCurrentRecruiterJobs(null);
        List<ApplicationDto> applications = enrichApplications(applicationService.getApplicationsByJobIds(jobIds(jobs)));
        List<InterviewDto> interviews = interviewService.getCurrentRecruiterInterviews();
        SubscriptionDto subscription = subscriptionService.getCurrentSubscription();

        model.addAttribute("pageTitle", "Recruiter Dashboard");
        model.addAttribute("profile", profile);
        model.addAttribute("jobs", jobs.stream().limit(5).toList());
        model.addAttribute("applications", applications.stream().limit(5).toList());
        model.addAttribute("interviews", interviews.stream().limit(5).toList());
        model.addAttribute("analytics", analyticsService.getCurrentRecruiterAnalytics());
        model.addAttribute("subscription", subscription);
        model.addAttribute("activeJobs", jobs.stream().filter(job -> job.getStatus() == JobStatus.OPEN).count());
        model.addAttribute("interviewCount", interviews.size());
        model.addAttribute("totalApplications", applications.size());
        model.addAttribute("shortlistedCount", applications.stream()
                .filter(application -> application.getStatus() == ApplicationStatus.SHORTLISTED)
                .count());
        return "recruiter/dashboard";
    }

    @GetMapping("/jobs")
    public String recruiterJobs(Model model) {
        model.addAttribute("pageTitle", "Manage Jobs");
        model.addAttribute("jobs", jobService.getCurrentRecruiterJobs(null));
        return "recruiter/jobs";
    }

    @GetMapping("/jobs/new")
    public String postJob(Model model) {
        ProfileDto profile = profileService.getCurrentProfile();
        JobDto job = JobDto.builder()
                .status(JobStatus.OPEN)
                .type(JobType.FULL_TIME)
                .company(profile.getCompanyName())
                .build();

        model.addAttribute("pageTitle", "Post Job");
        model.addAttribute("job", job);
        model.addAttribute("jobTypes", JobType.values());
        return "recruiter/post-job";
    }

    @PostMapping("/jobs/new")
    public String postJob(
            @Valid @ModelAttribute("job") JobDto job,
            BindingResult result,
            Model model
    ) {
        if (result.hasErrors()) {
            model.addAttribute("pageTitle", "Post Job");
            model.addAttribute("jobTypes", JobType.values());
            return "recruiter/post-job";
        }

        jobService.createJob(job);
        return "redirect:/recruiter/jobs?created=true";
    }

    @GetMapping("/jobs/{jobId}/edit")
    public String editJob(@PathVariable Long jobId, Model model) {
        model.addAttribute("pageTitle", "Edit Job");
        model.addAttribute("job", jobService.getJobById(jobId));
        model.addAttribute("jobTypes", JobType.values());
        return "recruiter/edit-job";
    }

    @PostMapping("/jobs/{jobId}/edit")
    public String editJob(
            @PathVariable Long jobId,
            @Valid @ModelAttribute("job") JobDto job,
            BindingResult result,
            Model model
    ) {
        if (result.hasErrors()) {
            model.addAttribute("pageTitle", "Edit Job");
            model.addAttribute("jobTypes", JobType.values());
            return "recruiter/edit-job";
        }

        jobService.updateJob(jobId, job);
        return "redirect:/recruiter/jobs?updated=true";
    }

    @PostMapping("/jobs/{jobId}/pause")
    public String pauseJob(@PathVariable Long jobId) {
        jobService.changeJobStatus(jobId, JobStatus.PAUSED);
        return "redirect:/recruiter/jobs?statusChanged=true";
    }

    @PostMapping("/jobs/{jobId}/close")
    public String closeJob(@PathVariable Long jobId) {
        jobService.changeJobStatus(jobId, JobStatus.CLOSED);
        return "redirect:/recruiter/jobs?statusChanged=true";
    }

    @PostMapping("/jobs/{jobId}/delete")
    public String deleteJob(@PathVariable Long jobId) {
        jobService.deleteJob(jobId);
        return "redirect:/recruiter/jobs?deleted=true";
    }

    @GetMapping("/applications")
    public String viewApplications(Model model) {
        List<JobDto> jobs = jobService.getCurrentRecruiterJobs(null);
        List<ApplicationDto> applications = enrichApplications(applicationService.getApplicationsByJobIds(jobIds(jobs)));

        model.addAttribute("pageTitle", "Applications");
        model.addAttribute("applications", applications);
        model.addAttribute("jobs", jobs);
        return "recruiter/applications";
    }

    @PostMapping("/applications/{applicationId}/shortlist")
    public String shortlistCandidate(@PathVariable UUID applicationId) {
        applicationService.updateStatus(applicationId, ApplicationStatus.SHORTLISTED);
        return "redirect:/recruiter/applications?shortlisted=true";
    }

    @PostMapping("/applications/{applicationId}/reject")
    public String rejectCandidate(@PathVariable UUID applicationId) {
        applicationService.updateStatus(applicationId, ApplicationStatus.REJECTED);
        return "redirect:/recruiter/applications?rejected=true";
    }

    @GetMapping("/interviews/schedule/{applicationId}")
    public String scheduleInterview(@PathVariable UUID applicationId, Model model) {
        ApplicationDto application = applicationService.getApplicationById(applicationId);
        InterviewDto interview = InterviewDto.builder().applicationId(applicationId).build();

        model.addAttribute("pageTitle", "Schedule Interview");
        model.addAttribute("application", application);
        model.addAttribute("interview", interview);
        model.addAttribute("interviewModes", com.hireconnect.web.enums.InterviewMode.values());
        return "recruiter/schedule-interview";
    }

    @PostMapping("/interviews/schedule")
    public String scheduleInterview(
            @Valid @ModelAttribute("interview") InterviewDto interview,
            BindingResult result,
            Model model
    ) {
        if (result.hasErrors()) {
            model.addAttribute("pageTitle", "Schedule Interview");
            model.addAttribute(
                    "application",
                    interview.getApplicationId() != null
                            ? applicationService.getApplicationById(interview.getApplicationId())
                            : ApplicationDto.builder().build()
            );
            model.addAttribute("interviewModes", com.hireconnect.web.enums.InterviewMode.values());
            return "recruiter/schedule-interview";
        }

        interviewService.scheduleInterview(interview);
        return "redirect:/recruiter/interviews?scheduled=true";
    }

    @GetMapping("/interviews")
    public String recruiterInterviews(Model model) {
        model.addAttribute("pageTitle", "Interviews");
        model.addAttribute("interviews", interviewService.getCurrentRecruiterInterviews());
        return "recruiter/interviews";
    }

    @GetMapping("/analytics")
    public String viewAnalytics(Model model) {
        model.addAttribute("pageTitle", "Recruiter Analytics");
        model.addAttribute("analytics", analyticsService.getCurrentRecruiterAnalytics());
        return "recruiter/analytics";
    }

    @GetMapping("/subscription")
    public String managePlan(Model model) {
        model.addAttribute("pageTitle", "Manage Subscription");
        model.addAttribute("subscription", subscriptionService.getCurrentSubscription());
        model.addAttribute("subscriptionHistory", subscriptionService.getSubscriptionHistory());
        model.addAttribute("plans", subscriptionService.getAvailablePlans());
        model.addAttribute("subscriptionRequest", new SubscriptionRequestDto());
        model.addAttribute("paymentMethods", PaymentMethod.values());
        model.addAttribute("subscriptionPlans", SubscriptionPlan.values());
        return "recruiter/subscription";
    }

    @PostMapping("/subscription")
    public String managePlan(
            @Valid @ModelAttribute("subscriptionRequest") SubscriptionRequestDto request,
            BindingResult result,
            Model model
    ) {
        if (result.hasErrors()) {
            model.addAttribute("pageTitle", "Manage Subscription");
            model.addAttribute("subscription", subscriptionService.getCurrentSubscription());
            model.addAttribute("subscriptionHistory", subscriptionService.getSubscriptionHistory());
            model.addAttribute("plans", subscriptionService.getAvailablePlans());
            model.addAttribute("paymentMethods", PaymentMethod.values());
            model.addAttribute("subscriptionPlans", SubscriptionPlan.values());
            return "recruiter/subscription";
        }

        SubscriptionDto currentSubscription = subscriptionService.getCurrentSubscription();
        if (currentSubscription == null) {
            subscriptionService.createSubscription(request);
        } else {
            subscriptionService.changePlan(currentSubscription.getSubscriptionId(), request);
        }

        return "redirect:/recruiter/subscription?updated=true";
    }

    @PostMapping("/subscription/{subscriptionId}/cancel")
    public String cancelSubscription(@PathVariable Integer subscriptionId) {
        subscriptionService.cancelSubscription(subscriptionId);
        return "redirect:/recruiter/subscription?cancelled=true";
    }

    @GetMapping("/invoices")
    public String viewInvoices(Model model) {
        model.addAttribute("pageTitle", "Invoices");
        model.addAttribute("invoices", subscriptionService.getCurrentUserInvoices());
        return "recruiter/invoices";
    }

    private List<Long> jobIds(List<JobDto> jobs) {
        return jobs.stream()
                .map(JobDto::getJobId)
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    private List<ApplicationDto> enrichApplications(List<ApplicationDto> applications) {
        Map<Long, JobDto> jobsById = jobService.getJobsByIds(
                        applications.stream()
                                .map(ApplicationDto::getJobId)
                                .filter(java.util.Objects::nonNull)
                                .toList()
                ).stream()
                .collect(Collectors.toMap(JobDto::getJobId, Function.identity()));

        Map<UUID, ProfileDto> candidatesById = applications.stream()
                .map(ApplicationDto::getCandidateId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(Collectors.toMap(Function.identity(), profileService::getCandidateProfile));

        applications.forEach(application -> {
            JobDto job = jobsById.get(application.getJobId());
            if (job != null) {
                application.setJobTitle(job.getTitle());
                application.setCompanyName(job.getCompany());
                application.setLocation(job.getLocation());
            }

            ProfileDto candidate = candidatesById.get(application.getCandidateId());
            if (candidate != null) {
                application.setCandidateName(candidate.getFullName());
                application.setCandidateEmail(candidate.getEmail());
            }
        });

        return applications;
    }
}
