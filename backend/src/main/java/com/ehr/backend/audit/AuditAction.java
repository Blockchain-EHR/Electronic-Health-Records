package com.ehr.backend.audit;

public enum AuditAction {

    RECORD_UPLOADED,
    RECORD_VIEWED,
    RECORD_DOWNLOADED,
    RECORD_VERIFIED,

    ACCESS_GRANTED,
    ACCESS_REVOKED
}