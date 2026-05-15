package com.hireconnect.auth.service;

import com.hireconnect.auth.dto.AdminUserResponse;
import com.hireconnect.auth.entity.UserCredential;
import com.hireconnect.auth.repository.AuthRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminUserServiceImpl implements AdminUserService {

    private final AuthRepository authRepository;

    @Override
    public List<AdminUserResponse> getAllUsers() {
        return authRepository.findAll()
                .stream()
                .sorted(Comparator.comparing(UserCredential::getCreatedAt).reversed())
                .map(this::mapUser)
                .toList();
    }

    @Override
    @Transactional
    public AdminUserResponse suspendUser(UUID userId) {
        UserCredential user = authRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));

        user.setActive(false);
        return mapUser(authRepository.save(user));
    }

    @Override
    @Transactional
    public AdminUserResponse activateUser(UUID userId) {
        UserCredential user = authRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));

        user.setActive(true);
        return mapUser(authRepository.save(user));
    }

    private AdminUserResponse mapUser(UserCredential user) {
        return AdminUserResponse.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .mobileNumber(user.getMobileNumber())
                .role(user.getRole().name())
                .active(user.isActive())
                .createdAt(user.getCreatedAt())
                .lastLoginAt(user.getLastLoginAt())
                .build();
    }
}
