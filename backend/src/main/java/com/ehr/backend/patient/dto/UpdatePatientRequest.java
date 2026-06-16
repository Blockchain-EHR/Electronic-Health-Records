package com.ehr.backend.patient.dto;

import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdatePatientRequest(

        @Past(message = "Birth date must be in the past")
        LocalDate birthDate,

        @Size(
                max = 10,
                message = "Blood type can contain at most 10 characters"
        )
        @Pattern(
                regexp = "(?i)^(A|B|AB|O)[+-]$",
                message = "Blood type must be one of A+, A-, B+, B-, AB+, AB-, O+ or O-"
        )
        String bloodType

) {
}
