package com.ehr.backend.blockchain;

public record BlockchainStatusResponse(
        boolean enabled,
        boolean ready,
        boolean connected,
        Long chainId,
        long expectedChainId,
        boolean chainIdMatches,
        String network,
        String contractAddress,
        boolean contractDeployed,
        String clientVersion,
        String error
) {
}