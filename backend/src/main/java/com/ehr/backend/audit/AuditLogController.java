package com.ehr.backend.audit;

import com.ehr.backend.audit.dto.AuditLogResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(
        AuditLogService auditLogService
    ) {
        this.auditLogService = auditLogService;
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public List<AuditLogResponse> getMyAuditLogs(
        Authentication authentication
    ) {
        return auditLogService.getMyAuditLogs(
            authentication.getName()
        );
    }
}