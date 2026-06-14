package com.ehr.backend.user;

import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String fullName,
        String email,
        Role role,
        String walletAddress
) {
}