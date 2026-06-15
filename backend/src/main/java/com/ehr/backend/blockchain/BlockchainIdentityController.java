package com.ehr.backend.blockchain;

import com.ehr.backend.access.AccessGrantService;
import com.ehr.backend.access.dto.AccessGrantOperationResponse;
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
    private final AccessGrantService accessGrantService;

    public BlockchainIdentityController(
        BlockchainIdentityService identityService,
        AccessGrantService accessGrantService
    ) {
        this.identityService = identityService;
        this.accessGrantService = accessGrantService;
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

    /*
     * Eski endpoint korunuyor.
     * Fakat işlem artık AccessGrantService üzerinden
     * geçtiği için DB ve audit log da güncelleniyor.
     */
    @PostMapping(
        "/access/doctors/{doctorUserId}"
    )
    @PreAuthorize("hasRole('PATIENT')")
    public BlockchainAccessResponse grantDoctorAccess(
        @PathVariable UUID doctorUserId,
        Authentication authentication
    ) {
        AccessGrantOperationResponse result =
            accessGrantService.grantAccess(
                authentication.getName(),
                doctorUserId
            );

        return new BlockchainAccessResponse(
            result.accessGrant().patientId(),
            result.accessGrant().doctorUserId(),
            result.accessGrant().doctorWalletAddress(),
            result.alreadyInRequestedState(),
            result.transactionHash()
        );
    }
}