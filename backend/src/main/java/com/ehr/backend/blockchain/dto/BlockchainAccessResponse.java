package com.ehr.backend.blockchain.dto;

import java.util.UUID;

public record BlockchainAccessResponse(
        UUID patientId,
        UUID doctorUserId,
        String doctorWalletAddress,
        boolean alreadyGranted,
        String transactionHash
) {
}