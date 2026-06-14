package com.ehr.backend.storage;

public record StoredFile(
        String originalFileName,
        String storedFileName,
        String storagePath,
        String contentType,
        long size
) {
}