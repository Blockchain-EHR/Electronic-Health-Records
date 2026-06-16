package com.ehr.backend.user;

import java.util.UUID;

public record DoctorListResponse(

        UUID id,

        String fullName,

        String email,

        String walletAddress,

        boolean blockchainReady

) {
}