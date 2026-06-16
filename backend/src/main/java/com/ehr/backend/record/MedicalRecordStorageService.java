package com.ehr.backend.record;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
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
        "png",
        "txt"
    );

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
        "application/pdf",
        "image/jpeg",
        "image/png",
        "text/plain",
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

        if (extension == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "File extension could not be determined"
            );
        }

        String storedFileName =
            UUID.randomUUID()
                + "."
                + extension.toLowerCase(Locale.ROOT);

        Path patientDirectory = rootLocation
            .resolve(patientId.toString())
            .normalize();

        if (!patientDirectory.startsWith(rootLocation)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Invalid patient storage directory"
            );
        }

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

            try (var inputStream = file.getInputStream()) {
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

    public StoredMedicalRecordResource load(
        String storagePath,
        String originalFileName
    ) {
        if (storagePath == null || storagePath.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Medical record storage path is missing"
            );
        }

        Path absolutePath = rootLocation
            .resolve(storagePath)
            .normalize();

        /*
         * Veritabanındaki storagePath değiştirilmiş olsa bile
         * uygulamanın storage klasörünün dışına çıkılmasını engeller.
         */
        if (!absolutePath.startsWith(rootLocation)) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Invalid medical record storage path"
            );
        }

        if (
            !Files.exists(absolutePath)
                || !Files.isRegularFile(absolutePath)
                || !Files.isReadable(absolutePath)
        ) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Medical record file could not be found"
            );
        }

        Resource resource = new FileSystemResource(absolutePath);
        MediaType mediaType = determineMediaType(
            originalFileName,
            absolutePath
        );

        try {
            return new StoredMedicalRecordResource(
                resource,
                absolutePath,
                mediaType,
                Files.size(absolutePath)
            );
        } catch (IOException exception) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Medical record file information could not be read",
                exception
            );
        }
    }

    public void delete(StoredMedicalRecordFile storedFile) {
        if (
            storedFile == null
                || storedFile.absolutePath() == null
        ) {
            return;
        }

        try {
            Files.deleteIfExists(storedFile.absolutePath());
        } catch (IOException ignored) {
            /*
             * Database save failed.
             * File cleanup was attempted.
             */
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

    private MediaType determineMediaType(
        String originalFileName,
        Path absolutePath
    ) {
        if (originalFileName != null) {
            var mediaTypeFromFileName =
                MediaTypeFactory.getMediaType(originalFileName);

            if (mediaTypeFromFileName.isPresent()) {
                return mediaTypeFromFileName.get();
            }
        }

        try {
            String detectedContentType =
                Files.probeContentType(absolutePath);

            if (
                detectedContentType != null
                    && !detectedContentType.isBlank()
            ) {
                return MediaType.parseMediaType(
                    detectedContentType
                );
            }
        } catch (
            IOException | InvalidMediaTypeException ignored
        ) {
            /*
             * Content type could not be detected.
             * application/octet-stream will be used.
             */
        }

        return MediaType.APPLICATION_OCTET_STREAM;
    }

    public record StoredMedicalRecordFile(
        String originalFileName,
        String storagePath,
        Path absolutePath
    ) {
    }

    public record StoredMedicalRecordResource(
        Resource resource,
        Path absolutePath,
        MediaType mediaType,
        long contentLength
    ) {
    }
}