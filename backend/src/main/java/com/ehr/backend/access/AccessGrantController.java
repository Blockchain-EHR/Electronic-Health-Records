package com.ehr.backend.access;

import com.ehr.backend.access.dto.AccessGrantOperationResponse;
import com.ehr.backend.access.dto.AccessGrantResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/access-grants")
@ConditionalOnProperty(
    prefix = "blockchain",
    name = "enabled",
    havingValue = "true"
)
public class AccessGrantController {

    private final AccessGrantService accessGrantService;

    public AccessGrantController(
        AccessGrantService accessGrantService
    ) {
        this.accessGrantService = accessGrantService;
    }

    @PostMapping("/doctors/{doctorUserId}")
    @PreAuthorize("hasRole('PATIENT')")
    public AccessGrantOperationResponse grantAccess(
        @PathVariable UUID doctorUserId,
        Authentication authentication
    ) {
        return accessGrantService.grantAccess(
            authentication.getName(),
            doctorUserId
        );
    }

    @DeleteMapping("/doctors/{doctorUserId}")
    @PreAuthorize("hasRole('PATIENT')")
    public AccessGrantOperationResponse revokeAccess(
        @PathVariable UUID doctorUserId,
        Authentication authentication
    ) {
        return accessGrantService.revokeAccess(
            authentication.getName(),
            doctorUserId
        );
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('PATIENT')")
    public List<AccessGrantResponse>
    getGrantedDoctors(
        Authentication authentication
    ) {
        return accessGrantService
            .getGrantedDoctors(
                authentication.getName()
            );
    }

    @GetMapping("/patients")
    @PreAuthorize("hasRole('DOCTOR')")
    public List<AccessGrantResponse>
    getAccessiblePatients(
        Authentication authentication
    ) {
        return accessGrantService
            .getAccessiblePatients(
                authentication.getName()
            );
    }
}