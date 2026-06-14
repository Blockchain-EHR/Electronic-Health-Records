package com.ehr.backend.patient;

import com.ehr.backend.patient.dto.PatientResponse;
import com.ehr.backend.patient.dto.UpdatePatientRequest;
import com.ehr.backend.user.Role;
import com.ehr.backend.user.User;
import com.ehr.backend.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PatientService {

    private final PatientRepository patientRepository;
    private final UserRepository userRepository;

    public PatientService(
            PatientRepository patientRepository,
            UserRepository userRepository
    ) {
        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public PatientResponse getCurrentPatient(String email) {
        User user = findPatientUserByEmail(email);
        Patient patient = findOrCreatePatient(user);

        return toPatientResponse(patient);
    }

    @Transactional
    public PatientResponse updateCurrentPatient(
            String email,
            UpdatePatientRequest request
    ) {
        User user = findPatientUserByEmail(email);
        Patient patient = findOrCreatePatient(user);

        if (request.birthDate() != null) {
            patient.setBirthDate(request.birthDate());
        }

        if (request.bloodType() != null) {
            patient.setBloodType(
                    request.bloodType()
                            .trim()
                            .toUpperCase()
            );
        }

        Patient updatedPatient = patientRepository.save(patient);

        return toPatientResponse(updatedPatient);
    }

    private User findPatientUserByEmail(String email) {
        User user = userRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "User not found"
                        )
                );

        if (user.getRole() != Role.PATIENT) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only patients can access patient profile operations"
            );
        }

        return user;
    }

    private Patient findOrCreatePatient(User user) {
        return patientRepository
                .findByUserId(user.getId())
                .orElseGet(() -> {
                    Patient patient = Patient.builder()
                            .user(user)
                            .build();

                    return patientRepository.save(patient);
                });
    }

    private PatientResponse toPatientResponse(Patient patient) {
        User user = patient.getUser();

        return new PatientResponse(
                patient.getId(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getWalletAddress(),
                patient.getBirthDate(),
                patient.getBloodType(),
                patient.getCreatedAt()
        );
    }
}