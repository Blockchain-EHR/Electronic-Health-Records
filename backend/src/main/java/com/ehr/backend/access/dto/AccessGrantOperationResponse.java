package com.ehr.backend.access.dto;

public record AccessGrantOperationResponse(
    String operation,
    boolean alreadyInRequestedState,
    String transactionHash,
    AccessGrantResponse accessGrant
) {
}