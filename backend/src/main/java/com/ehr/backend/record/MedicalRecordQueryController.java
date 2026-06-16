package com.ehr.backend.record;

import com.ehr.backend.record.MedicalRecordQueryService.MedicalRecordDownload;
import com.ehr.backend.record.dto.MedicalRecordResponse;
import com.ehr.backend.record.dto.MedicalRecordVerificationResponse;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/medical-records")
public class MedicalRecordQueryController {

    private final MedicalRecordQueryService queryService;

    public MedicalRecordQueryController(
        MedicalRecordQueryService queryService
    ) {
        this.queryService = queryService;
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<List<MedicalRecordResponse>>
    getMyRecords(Authentication authentication) {
        return ResponseEntity.ok(
            queryService.listOwnRecords(
                authentication.getName()
            )
        );
    }

    @GetMapping("/patient/{patientId}")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<List<MedicalRecordResponse>>
    getPatientRecords(
        @PathVariable UUID patientId,
        Authentication authentication
    ) {
        return ResponseEntity.ok(
            queryService.listPatientRecordsForDoctor(
                authentication.getName(),
                patientId
            )
        );
    }

    @GetMapping("/{recordId}")
    @PreAuthorize(
        "hasAnyRole('PATIENT', 'DOCTOR')"
    )
    public ResponseEntity<MedicalRecordResponse>
    getRecord(
        @PathVariable UUID recordId,
        Authentication authentication
    ) {
        return ResponseEntity.ok(
            queryService.getRecord(
                authentication.getName(),
                recordId
            )
        );
    }

    @GetMapping("/{recordId}/download")
    @PreAuthorize(
        "hasAnyRole('PATIENT', 'DOCTOR')"
    )
    public ResponseEntity<Resource> downloadRecord(
        @PathVariable UUID recordId,
        Authentication authentication
    ) {
        MedicalRecordDownload download =
            queryService.prepareDownload(
                authentication.getName(),
                recordId
            );

        ContentDisposition contentDisposition =
            ContentDisposition
                .attachment()
                .filename(
                    download.fileName(),
                    StandardCharsets.UTF_8
                )
                .build();

        return ResponseEntity
            .ok()
            .header(
                HttpHeaders.CONTENT_DISPOSITION,
                contentDisposition.toString()
            )
            .header("Pragma", "no-cache")
            .header(
                "X-Content-Type-Options",
                "nosniff"
            )
            .cacheControl(CacheControl.noStore())
            .contentType(download.mediaType())
            .contentLength(download.contentLength())
            .body(download.resource());
    }

    @GetMapping("/{recordId}/verify")
    @PreAuthorize(
        "hasAnyRole('PATIENT', 'DOCTOR')"
    )
    public ResponseEntity<
        MedicalRecordVerificationResponse
    > verifyRecord(
        @PathVariable UUID recordId,
        Authentication authentication
    ) {
        return ResponseEntity.ok(
            queryService.verifyRecord(
                authentication.getName(),
                recordId
            )
        );
    }
}