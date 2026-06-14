package com.ehr.backend.record;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class MedicalRecordStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf",
            "jpg",
            "jpeg",
            "png"
    );

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/jpeg",
            "image/png",
            "application/octet-stream"
    );

    private final Path rootLocation;

    public MedicalRecordStorageService(
            @Value(
                    "${app.storage.medical-records-dir:"
                            + "uploads/medical-records}"
            )
            String storageDirectory
    ) {
        this.rootLocation = Path.of(storageDirectory)
                .toAbsolutePath()
                .normalize();

        try {
            Files.createDirectories(rootLocation);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not initialize medical record storage directory",
                    exception
            );
        }
    }

    public StoredMedicalRecordFile store(
            UUID patientId,
            MultipartFile file
    ) {
        validateFile(file);

        String originalFileName = StringUtils.cleanPath(
                Objects.requireNonNullElse(
                        file.getOriginalFilename(),
                        "medical-record"
                )
        );

        String extension = StringUtils.getFilenameExtension(
                originalFileName
        );

        String storedFileName =
                UUID.randomUUID()
                        + "."
                        + extension.toLowerCase(Locale.ROOT);

        Path patientDirectory = rootLocation
                .resolve(patientId.toString())
                .normalize();

        try {
            Files.createDirectories(patientDirectory);

            Path destination = patientDirectory
                    .resolve(storedFileName)
                    .normalize();

            if (!destination.startsWith(patientDirectory)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid file path"
                );
            }

            try (
                    var inputStream = file.getInputStream()
            ) {
                Files.copy(
                        inputStream,
                        destination,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

            String databasePath = rootLocation
                    .relativize(destination)
                    .toString()
                    .replace(File.separatorChar, '/');

            return new StoredMedicalRecordFile(
                    originalFileName,
                    databasePath,
                    destination
            );

        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not store the uploaded file",
                    exception
            );
        }
    }

    public void delete(StoredMedicalRecordFile storedFile) {
        if (storedFile == null || storedFile.absolutePath() == null) {
            return;
        }

        try {
            Files.deleteIfExists(storedFile.absolutePath());
        } catch (IOException ignored) {
            // Database save failed. File cleanup was attempted.
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Uploaded file cannot be empty"
            );
        }

        String originalFileName = StringUtils.cleanPath(
                Objects.requireNonNullElse(
                        file.getOriginalFilename(),
                        ""
                )
        );

        if (originalFileName.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File name cannot be empty"
            );
        }

        if (originalFileName.contains("..")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid file name"
            );
        }

        String extension = StringUtils.getFilenameExtension(
                originalFileName
        );

        if (
                extension == null
                        || !ALLOWED_EXTENSIONS.contains(
                        extension.toLowerCase(Locale.ROOT)
                )
        ) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only PDF, JPG, JPEG and PNG files are allowed"
            );
        }

        String contentType = file.getContentType();

        if (
                contentType != null
                        && !contentType.isBlank()
                        && !ALLOWED_CONTENT_TYPES.contains(
                        contentType.toLowerCase(Locale.ROOT)
                )
        ) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported file content type"
            );
        }
    }

    public record StoredMedicalRecordFile(
            String originalFileName,
            String storagePath,
            Path absolutePath
    ) {
    }
}