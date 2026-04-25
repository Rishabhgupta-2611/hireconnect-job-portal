package com.hireconnect.auth.controller;

import com.hireconnect.auth.dto.AdminUserResponse;
import com.hireconnect.auth.service.AdminUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth/admin/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserResource {

    private final AdminUserService adminUserService;

    @GetMapping
    public ResponseEntity<List<AdminUserResponse>> getAllUsers() {
        return ResponseEntity.ok(adminUserService.getAllUsers());
    }

    @PatchMapping("/{userId}/suspend")
    public ResponseEntity<AdminUserResponse> suspendUser(@PathVariable UUID userId) {
        return ResponseEntity.ok(adminUserService.suspendUser(userId));
    }

    @PatchMapping("/{userId}/activate")
    public ResponseEntity<AdminUserResponse> activateUser(@PathVariable UUID userId) {
        return ResponseEntity.ok(adminUserService.activateUser(userId));
    }
}
