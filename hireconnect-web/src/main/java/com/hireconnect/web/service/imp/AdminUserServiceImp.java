package com.hireconnect.web.service.imp;

import com.hireconnect.web.client.AuthClient;
import com.hireconnect.web.dto.AdminUserDto;
import com.hireconnect.web.dto.ProfileDto;
import com.hireconnect.web.enums.UserStatus;
import com.hireconnect.web.exception.ResourceNotFoundException;
import com.hireconnect.web.exception.ServiceUnavailableException;
import com.hireconnect.web.service.AdminUserService;
import com.hireconnect.web.service.ProfileService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminUserServiceImp implements AdminUserService {

    private final AuthClient authClient;
    private final ProfileService profileService;

    @Override
    public List<AdminUserDto> getAllUsers() {
        Map<UUID, ProfileDto> profilesByUserId = new HashMap<>();
        profileService.getAllCandidateProfiles()
                .forEach(profile -> profilesByUserId.put(profile.getUserId(), profile));
        profileService.getAllRecruiterProfiles()
                .forEach(profile -> profilesByUserId.put(profile.getUserId(), profile));

        return authClient.getAllUsers()
                .stream()
                .map(user -> mergeWithProfile(user, profilesByUserId.get(user.getUserId())))
                .sorted(Comparator.comparing(AdminUserDto::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    @Override
    public void suspendUser(UUID userId) {
        try {
            authClient.suspendUser(userId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("User not found.");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to suspend the selected user.");
        }
    }

    private AdminUserDto mergeWithProfile(AdminUserDto authUser, ProfileDto profile) {
        if (profile == null) {
            authUser.setStatus(authUser.isActive() ? UserStatus.ACTIVE : UserStatus.SUSPENDED);
            return authUser;
        }

        return AdminUserDto.builder()
                .userId(authUser.getUserId())
                .profileId(profile.getProfileId())
                .fullName(profile.getFullName())
                .email(authUser.getEmail())
                .mobile(profile.getMobile() != null ? profile.getMobile() : authUser.getMobile())
                .role(authUser.getRole())
                .status(authUser.isActive() ? UserStatus.ACTIVE : UserStatus.SUSPENDED)
                .active(authUser.isActive())
                .companyName(profile.getCompanyName())
                .location(profile.getLocation() != null ? profile.getLocation() : profile.getOfficeLocation())
                .createdAt(authUser.getCreatedAt())
                .build();
    }
}
