package com.ehr.backend.blockchain.dto;

import com.ehr.backend.user.Role;

import java.util.UUID;

public record BlockchainIdentityResponse(
        UUID userId,
        Role role,
        String walletAddress,
        String blockchainPatientId,
        boolean alreadyRegistered,
        String transactionHash
) {
}