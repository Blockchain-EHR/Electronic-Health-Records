package com.ehr.backend.access;

import com.ehr.backend.patient.Patient;
import com.ehr.backend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "access_grants",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_access_grant_patient_doctor",
            columnNames = {
                "patient_id",
                "doctor_user_id"
            }
        )
    },
    indexes = {
        @Index(
            name = "idx_access_grants_patient",
            columnList = "patient_id"
        ),
        @Index(
            name = "idx_access_grants_doctor",
            columnList = "doctor_user_id"
        ),
        @Index(
            name = "idx_access_grants_active",
            columnList = "active"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccessGrant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "patient_id",
        nullable = false
    )
    private Patient patient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "doctor_user_id",
        nullable = false
    )
    private User doctor;

    @Column(nullable = false)
    private boolean active;

    @Column(
        name = "grant_transaction_hash",
        length = 66
    )
    private String grantTransactionHash;

    @Column(
        name = "revoke_transaction_hash",
        length = 66
    )
    private String revokeTransactionHash;

    @Column(name = "granted_at")
    private LocalDateTime grantedAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(
        name = "created_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime createdAt;

    @Column(
        name = "updated_at",
        nullable = false
    )
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();

        if (createdAt == null) {
            createdAt = now;
        }

        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}