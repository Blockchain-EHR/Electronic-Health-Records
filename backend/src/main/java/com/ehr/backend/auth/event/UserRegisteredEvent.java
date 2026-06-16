package com.ehr.backend.auth.event;

import java.util.UUID;

public record UserRegisteredEvent(
        UUID userId,
        String email,
        String walletAddress
) {
}