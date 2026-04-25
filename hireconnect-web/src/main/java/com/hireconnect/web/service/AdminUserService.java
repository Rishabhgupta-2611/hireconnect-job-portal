package com.hireconnect.web.service;

import com.hireconnect.web.dto.AdminUserDto;

import java.util.List;
import java.util.UUID;

public interface AdminUserService {

    List<AdminUserDto> getAllUsers();

    void suspendUser(UUID userId);
}
