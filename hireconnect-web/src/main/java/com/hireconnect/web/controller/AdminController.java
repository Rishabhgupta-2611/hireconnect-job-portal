package com.hireconnect.web.controller;

import com.hireconnect.web.dto.AdminUserDto;
import com.hireconnect.web.dto.AnalyticsDto;
import com.hireconnect.web.dto.JobDto;
import com.hireconnect.web.dto.SubscriptionDto;
import com.hireconnect.web.service.AdminUserService;
import com.hireconnect.web.service.AnalyticsService;
import com.hireconnect.web.service.JobService;
import com.hireconnect.web.service.ReportService;
import com.hireconnect.web.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;
import java.util.UUID;

@Controller
@RequiredArgsConstructor
@RequestMapping("/admin")
public class AdminController {

    private final AdminUserService adminUserService;
    private final JobService jobService;
    private final AnalyticsService analyticsService;
    private final SubscriptionService subscriptionService;
    private final ReportService reportService;

    @GetMapping("/dashboard")
    public String adminDashboard(Model model) {
        List<AdminUserDto> users = adminUserService.getAllUsers();
        List<JobDto> jobs = jobService.getAdminJobs();
        List<SubscriptionDto> subscriptions = subscriptionService.getAllSubscriptions();
        AnalyticsDto analytics = analyticsService.getPlatformAnalytics();

        model.addAttribute("pageTitle", "Admin Dashboard");
        model.addAttribute("users", users.stream().limit(8).toList());
        model.addAttribute("jobs", jobs.stream().limit(8).toList());
        model.addAttribute("subscriptions", subscriptions.stream().limit(8).toList());
        model.addAttribute("analytics", analytics);
        model.addAttribute("totalUsers", users.size());
        model.addAttribute("totalCandidates", users.stream().filter(user -> user.getRole() == com.hireconnect.web.enums.UserRole.CANDIDATE).count());
        model.addAttribute("totalRecruiters", users.stream().filter(user -> user.getRole() == com.hireconnect.web.enums.UserRole.RECRUITER).count());
        model.addAttribute("totalJobs", jobs.size());
        model.addAttribute("activeSubscriptions", subscriptions.stream().filter(subscription -> subscription.getStatus() == com.hireconnect.web.enums.SubscriptionStatus.ACTIVE).count());
        return "admin/dashboard";
    }

    @GetMapping("/users")
    public String manageUsers(Model model) {
        model.addAttribute("pageTitle", "Manage Users");
        model.addAttribute("users", adminUserService.getAllUsers());
        return "admin/users";
    }

    @GetMapping("/jobs")
    public String viewAllJobs(Model model) {
        model.addAttribute("pageTitle", "All Jobs");
        model.addAttribute("jobs", jobService.getAdminJobs());
        return "admin/jobs";
    }

    @PostMapping("/users/{userId}/suspend")
    public String suspendUser(@PathVariable UUID userId) {
        adminUserService.suspendUser(userId);
        return "redirect:/admin/users?suspended=true";
    }

    @GetMapping("/analytics")
    public String viewPlatformAnalytics(Model model) {
        model.addAttribute("pageTitle", "Platform Analytics");
        model.addAttribute("analytics", analyticsService.getPlatformAnalytics());
        return "admin/analytics";
    }

    @GetMapping("/subscriptions")
    public String manageSubscriptions(Model model) {
        model.addAttribute("pageTitle", "Subscriptions");
        model.addAttribute("subscriptions", subscriptionService.getAllSubscriptions());
        return "admin/subscriptions";
    }

    @GetMapping("/invoices")
    public String viewAllInvoices(Model model) {
        model.addAttribute("pageTitle", "Invoices");
        model.addAttribute("invoices", subscriptionService.getAllInvoices());
        return "admin/invoices";
    }

    @GetMapping("/report/export")
    public ResponseEntity<byte[]> exportReport() {
        List<AdminUserDto> users = adminUserService.getAllUsers();
        List<JobDto> jobs = jobService.getAdminJobs();
        List<SubscriptionDto> subscriptions = subscriptionService.getAllSubscriptions();
        byte[] report = reportService.exportPlatformReport(
                analyticsService.getPlatformAnalytics(),
                users,
                jobs,
                subscriptions
        );

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=hireconnect-platform-report.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(report);
    }
}
