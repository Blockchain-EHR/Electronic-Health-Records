package com.ehr.backend.blockchain;

import com.ehr.backend.blockchain.dto.BlockchainAccessResponse;
import com.ehr.backend.blockchain.dto.BlockchainIdentityResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/blockchain")
@ConditionalOnProperty(
        prefix = "blockchain",
        name = "enabled",
        havingValue = "true"
)
public class BlockchainIdentityController {

    private final BlockchainIdentityService identityService;

    public BlockchainIdentityController(
            BlockchainIdentityService identityService
    ) {
        this.identityService = identityService;
    }

    @PostMapping("/identity/sync")
    @PreAuthorize(
            "hasAnyRole('DOCTOR', 'PATIENT')"
    )
    public BlockchainIdentityResponse syncIdentity(
            Authentication authentication
    ) {
        return identityService.syncCurrentUser(
                authentication.getName()
        );
    }

    @PostMapping(
            "/access/doctors/{doctorUserId}"
    )
    @PreAuthorize("hasRole('PATIENT')")
    public BlockchainAccessResponse grantDoctorAccess(
            @PathVariable UUID doctorUserId,
            Authentication authentication
    ) {
        return identityService.grantDoctorAccess(
                authentication.getName(),
                doctorUserId
        );
    }
}