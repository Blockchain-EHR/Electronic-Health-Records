package com.ehr.backend.record;

import com.ehr.backend.patient.Patient;
import com.ehr.backend.user.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "medical_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicalRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private User doctor;

    @Column(nullable = false)
    private String fileName;

    @Column(nullable = false, length = 500)
    private String storagePath;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RecordType recordType;

    @Column(length = 66, unique = true)
    private String recordHash;

    @Column(length = 66, unique = true)
    private String transactionHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BlockchainStatus blockchainStatus;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (blockchainStatus == null) {
            blockchainStatus = BlockchainStatus.NOT_SUBMITTED;
        }

        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}