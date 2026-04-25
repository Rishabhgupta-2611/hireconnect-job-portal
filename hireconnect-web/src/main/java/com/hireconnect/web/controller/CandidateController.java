package com.hireconnect.web.controller;

import com.hireconnect.web.dto.ApplicationDto;
import com.hireconnect.web.dto.ApplicationRequestDto;
import com.hireconnect.web.dto.AuthSession;
import com.hireconnect.web.dto.BookmarkJobDto;
import com.hireconnect.web.dto.InterviewDto;
import com.hireconnect.web.dto.JobDto;
import com.hireconnect.web.dto.LoginRequest;
import com.hireconnect.web.dto.NotificationDto;
import com.hireconnect.web.dto.ProfileDto;
import com.hireconnect.web.dto.RegisterRequest;
import com.hireconnect.web.exception.BadRequestException;
import com.hireconnect.web.exception.UnauthorizedException;
import com.hireconnect.web.security.WebUserPrincipal;
import com.hireconnect.web.service.ApplicationService;
import com.hireconnect.web.service.AuthService;
import com.hireconnect.web.service.InterviewService;
import com.hireconnect.web.service.JobService;
import com.hireconnect.web.service.NotificationService;
import com.hireconnect.web.service.ProfileService;
import com.hireconnect.web.service.UserSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Controller
@RequiredArgsConstructor
@RequestMapping
public class CandidateController {

    private final AuthService authService;
    private final UserSessionService userSessionService;
    private final ProfileService profileService;
    private final JobService jobService;
    private final ApplicationService applicationService;
    private final InterviewService interviewService;
    private final NotificationService notificationService;

    @Value("${api-gateway.url:http://localhost:8080}")
    private String apiGatewayUrl;

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("pageTitle", "HireConnect");
        model.addAttribute("featuredJobs", jobService.getOpenJobs().stream().limit(6).toList());
        return "index";
    }

    @GetMapping("/login")
    public String login(Model model) {
        if (!model.containsAttribute("loginRequest")) {
            model.addAttribute("loginRequest", new LoginRequest());
        }
        model.addAttribute("pageTitle", "Sign In");
        return "auth/login";
    }

    @PostMapping("/login")
    public String login(
            @Valid @ModelAttribute("loginRequest") LoginRequest request,
            BindingResult result,
            HttpServletRequest servletRequest,
            Model model
    ) {
        if (result.hasErrors()) {
            model.addAttribute("pageTitle", "Sign In");
            return "auth/login";
        }

        try {
            AuthSession authSession = authService.login(request);
            userSessionService.establishSession(authSession, servletRequest);
            return "redirect:" + landingPage(authSession.getRole());
        } catch (BadRequestException | UnauthorizedException ex) {
            result.reject("login.failed", ex.getMessage());
            model.addAttribute("pageTitle", "Sign In");
            return "auth/login";
        }
    }

    @GetMapping("/register")
    public String register(Model model) {
        if (!model.containsAttribute("registerRequest")) {
            model.addAttribute("registerRequest", new RegisterRequest());
        }
        model.addAttribute("pageTitle", "Create Account");
        return "auth/register";
    }

    @PostMapping("/register")
    public String register(
            @Valid @ModelAttribute("registerRequest") RegisterRequest request,
            BindingResult result,
            HttpServletRequest servletRequest,
            Model model
    ) {
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            result.rejectValue("confirmPassword", "password.mismatch", "Passwords do not match.");
        }

        if (result.hasErrors()) {
            model.addAttribute("pageTitle", "Create Account");
            return "auth/register";
        }

        try {
            AuthSession authSession = authService.register(request);
            userSessionService.establishSession(authSession, servletRequest);
            profileService.bootstrapCurrentUserProfile(request);
            return "redirect:" + landingPage(authSession.getRole()) + "?registered=true";
        } catch (BadRequestException ex) {
            result.reject("register.failed", ex.getMessage());
            model.addAttribute("pageTitle", "Create Account");
            return "auth/register";
        }
    }

    @GetMapping("/oauth2/authorization/github")
    public String githubLogin() {
        return "redirect:" + apiGatewayUrl + "/oauth2/authorization/github";
    }

    @GetMapping("/auth/callback")
    public String authCallback(
            @CookieValue(name = "access_token", required = false) String accessToken,
            @CookieValue(name = "refresh_token", required = false) String refreshToken,
            HttpServletRequest request
    ) {
        if (accessToken == null || accessToken.isBlank()) {
            return "redirect:/login?oauthError=true";
        }

        userSessionService.establishSession(accessToken, refreshToken, request);
        WebUserPrincipal currentUser = userSessionService.requireCurrentUser();
        return "redirect:" + landingPage(currentUser.getRole()) + "?oauth=true";
    }

    @GetMapping("/candidate/dashboard")
    public String candidateDashboard(Model model) {
        ProfileDto profile = profileService.getCurrentProfile();
        List<ApplicationDto> applications = enrichApplications(applicationService.getCurrentCandidateApplications());
        List<InterviewDto> interviews = interviewService.getCurrentCandidateInterviews();
        List<BookmarkJobDto> savedJobs = profileService.getSavedJobs();

        model.addAttribute("pageTitle", "Candidate Dashboard");
        model.addAttribute("profile", profile);
        model.addAttribute("applications", applications.stream().limit(5).toList());
        model.addAttribute("interviews", interviews.stream().limit(5).toList());
        model.addAttribute("savedJobs", savedJobs.stream().limit(5).toList());
        model.addAttribute("notificationCount", notificationService.getUnreadCount());
        return "candidate/dashboard";
    }

    @GetMapping("/candidate/profile")
    public String viewProfile(Model model) {
        model.addAttribute("pageTitle", "My Profile");
        model.addAttribute("profile", profileService.getCurrentProfile());
        return "candidate/profile";
    }

    @GetMapping("/candidate/jobs")
    public String searchJobs(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Long selectedJobId,
            Model model
    ) {
        populateJobSearchPage(model, title, category, location, selectedJobId, new ApplicationRequestDto());
        return "candidate/jobs";
    }

    @PostMapping("/candidate/jobs/{jobId}/apply")
    public String applyForJob(
            @PathVariable Long jobId,
            @Valid @ModelAttribute("applicationRequest") ApplicationRequestDto applicationRequest,
            BindingResult result,
            Model model
    ) {
        applicationRequest.setJobId(jobId);
        if ((applicationRequest.getResumeUrl() == null || applicationRequest.getResumeUrl().isBlank())) {
            ProfileDto profile = profileService.getCurrentProfile();
            applicationRequest.setResumeUrl(profile.getResumeUrl());
        }

        if (applicationRequest.getResumeUrl() == null || applicationRequest.getResumeUrl().isBlank()) {
            result.rejectValue("resumeUrl", "resume.required", "Please add a resume URL before applying.");
        }

        if (result.hasErrors()) {
            JobDto job = jobService.getJobById(jobId);
            populateJobSearchPage(model, job.getTitle(), job.getCategory(), job.getLocation(), jobId, applicationRequest);
            return "candidate/jobs";
        }

        applicationService.applyForJob(applicationRequest);
        return "redirect:/candidate/applications?applied=true";
    }

    @GetMapping("/candidate/applications")
    public String viewApplications(Model model) {
        model.addAttribute("pageTitle", "My Applications");
        model.addAttribute("applications", enrichApplications(applicationService.getCurrentCandidateApplications()));
        return "candidate/applications";
    }

    @GetMapping("/candidate/interviews")
    public String viewInterviews(Model model) {
        model.addAttribute("pageTitle", "My Interviews");
        model.addAttribute("interviews", interviewService.getCurrentCandidateInterviews());
        return "candidate/interviews";
    }

    @GetMapping("/candidate/notifications")
    public String viewNotifications(Model model) {
        model.addAttribute("pageTitle", "Notifications");
        model.addAttribute("notifications", notificationService.getCurrentUserNotifications());
        model.addAttribute("notificationCount", notificationService.getUnreadCount());
        return "candidate/notifications";
    }

    @PostMapping("/candidate/notifications/{notificationId}/read")
    public String markNotificationAsRead(@PathVariable java.util.UUID notificationId) {
        notificationService.markAsRead(notificationId);
        return "redirect:/candidate/notifications";
    }

    @PostMapping("/candidate/jobs/{jobId}/bookmark")
    public String bookmarkJob(@PathVariable Long jobId) {
        profileService.bookmarkJob(jobId);
        return "redirect:/candidate/jobs?bookmarked=true&selectedJobId=" + jobId;
    }

    @GetMapping("/access-denied")
    public String accessDenied(Model model) {
        model.addAttribute("pageTitle", "Access Denied");
        return "common/access-denied";
    }

    @GetMapping("/error")
    public String errorPage(Model model) {
        model.addAttribute("pageTitle", "Something Went Wrong");
        return "common/error";
    }

    private void populateJobSearchPage(
            Model model,
            String title,
            String category,
            String location,
            Long selectedJobId,
            ApplicationRequestDto applicationRequest
    ) {
        List<JobDto> jobs = hasSearchFilters(title, category, location)
                ? jobService.searchJobs(title, category, location)
                : jobService.getOpenJobs();

        ProfileDto profile = profileService.getCurrentProfile();
        JobDto selectedJob = resolveSelectedJob(jobs, selectedJobId);

        if (applicationRequest.getResumeUrl() == null || applicationRequest.getResumeUrl().isBlank()) {
            applicationRequest.setResumeUrl(profile.getResumeUrl());
        }
        if (selectedJob != null) {
            applicationRequest.setJobId(selectedJob.getJobId());
        }

        model.addAttribute("pageTitle", "Search Jobs");
        model.addAttribute("jobs", jobs);
        model.addAttribute("selectedJob", selectedJob);
        model.addAttribute("savedJobs", profileService.getSavedJobs());
        model.addAttribute("profile", profile);
        model.addAttribute("applicationRequest", applicationRequest);
        model.addAttribute("titleFilter", title);
        model.addAttribute("categoryFilter", category);
        model.addAttribute("locationFilter", location);
    }

    private List<ApplicationDto> enrichApplications(List<ApplicationDto> applications) {
        Map<Long, JobDto> jobsById = jobService.getJobsByIds(
                        applications.stream()
                                .map(ApplicationDto::getJobId)
                                .filter(java.util.Objects::nonNull)
                                .toList()
                ).stream()
                .collect(Collectors.toMap(JobDto::getJobId, Function.identity()));

        applications.forEach(application -> {
            JobDto job = jobsById.get(application.getJobId());
            if (job != null) {
                application.setJobTitle(job.getTitle());
                application.setCompanyName(job.getCompany());
                application.setLocation(job.getLocation());
            }
        });

        return applications;
    }

    private JobDto resolveSelectedJob(List<JobDto> jobs, Long selectedJobId) {
        if (selectedJobId != null) {
            return jobs.stream()
                    .filter(job -> selectedJobId.equals(job.getJobId()))
                    .findFirst()
                    .orElseGet(() -> jobService.getJobById(selectedJobId));
        }
        return jobs.isEmpty() ? null : jobs.getFirst();
    }

    private boolean hasSearchFilters(String title, String category, String location) {
        return (title != null && !title.isBlank())
                || (category != null && !category.isBlank())
                || (location != null && !location.isBlank());
    }

    private String landingPage(String role) {
        if ("ADMIN".equalsIgnoreCase(role)) {
            return "/admin/dashboard";
        }
        if ("RECRUITER".equalsIgnoreCase(role)) {
            return "/recruiter/dashboard";
        }
        return "/candidate/dashboard";
    }
}
