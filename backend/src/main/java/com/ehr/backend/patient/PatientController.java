package com.ehr.backend.patient;

import com.ehr.backend.patient.dto.PatientResponse;
import com.ehr.backend.patient.dto.UpdatePatientRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/patients")
@PreAuthorize("hasRole('PATIENT')")
public class PatientController {

    private final PatientService patientService;

    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    @GetMapping("/me")
    public PatientResponse getCurrentPatient(
            Authentication authentication
    ) {
        return patientService.getCurrentPatient(
                authentication.getName()
        );
    }

    @PutMapping("/me")
    public PatientResponse updateCurrentPatient(
            Authentication authentication,
            @Valid @RequestBody UpdatePatientRequest request
    ) {
        return patientService.updateCurrentPatient(
                authentication.getName(),
                request
        );
    }
}