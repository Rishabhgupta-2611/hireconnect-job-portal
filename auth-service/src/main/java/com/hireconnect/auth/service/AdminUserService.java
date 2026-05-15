package com.hireconnect.auth.service;

import com.hireconnect.auth.dto.AdminUserResponse;

import java.util.List;
import java.util.UUID;

public interface AdminUserService {

    List<AdminUserResponse> getAllUsers();

    AdminUserResponse suspendUser(UUID userId);

    AdminUserResponse activateUser(UUID userId);
}
