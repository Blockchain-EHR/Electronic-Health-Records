package com.ehr.backend.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf",
            "jpg",
            "jpeg",
            "png"
    );

    private final Path uploadDirectory;

    public FileStorageService(
            @Value("${app.storage.upload-dir:uploads/medical-records}")
            String uploadDirectory
    ) {
        this.uploadDirectory = Paths.get(uploadDirectory)
                .toAbsolutePath()
                .normalize();

        initializeUploadDirectory();
    }

    public StoredFile store(MultipartFile file) {
        validateFile(file);

        String originalFileName = sanitizeFileName(
                file.getOriginalFilename()
        );

        String extension = extractAndValidateExtension(
                originalFileName
        );

        String storedFileName = UUID.randomUUID()
                + "."
                + extension;

        Path targetLocation = uploadDirectory
                .resolve(storedFileName)
                .normalize();

        validatePathInsideUploadDirectory(targetLocation);

        try (InputStream inputStream = file.getInputStream()) {
            Files.copy(inputStream, targetLocation);
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "The medical record file could not be stored",
                    exception
            );
        }

        return new StoredFile(
                originalFileName,
                storedFileName,
                targetLocation.toString(),
                normalizeContentType(file.getContentType()),
                file.getSize()
        );
    }

    public Resource loadAsResource(String storagePath) {
        Path filePath = resolveStoragePath(storagePath);

        try {
            Resource resource = new UrlResource(
                    filePath.toUri()
            );

            if (!resource.exists() || !resource.isReadable()) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Medical record file not found"
                );
            }

            return resource;
        } catch (MalformedURLException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Medical record file could not be loaded",
                    exception
            );
        }
    }

    public void delete(String storagePath) {
        if (storagePath == null || storagePath.isBlank()) {
            return;
        }

        Path filePath = resolveStoragePath(storagePath);

        try {
            Files.deleteIfExists(filePath);
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Medical record file could not be deleted",
                    exception
            );
        }
    }

    public Path resolveStoragePath(String storagePath) {
        if (storagePath == null || storagePath.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Storage path cannot be empty"
            );
        }

        Path filePath = Paths.get(storagePath);

        if (!filePath.isAbsolute()) {
            filePath = uploadDirectory.resolve(filePath);
        }

        filePath = filePath.toAbsolutePath().normalize();

        validatePathInsideUploadDirectory(filePath);

        return filePath;
    }

    private void initializeUploadDirectory() {
        try {
            Files.createDirectories(uploadDirectory);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "The medical record upload directory could not be created",
                    exception
            );
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Medical record file cannot be empty"
            );
        }
    }

    private String sanitizeFileName(String originalFileName) {
        if (originalFileName == null || originalFileName.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File name cannot be empty"
            );
        }

        String normalizedFileName = originalFileName
                .replace("\\", "/");

        String cleanedFileName = StringUtils.cleanPath(
                normalizedFileName
        );

        Path fileNamePath;

        try {
            fileNamePath = Paths.get(cleanedFileName);
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File name is invalid"
            );
        }

        Path finalFileNamePath = fileNamePath.getFileName();

        if (finalFileNamePath == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File name is invalid"
            );
        }

        String finalFileName = finalFileNamePath.toString();

        if (
                finalFileName.isBlank()
                        || finalFileName.contains("..")
        ) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File name is invalid"
            );
        }

        return finalFileName;
    }

    private String extractAndValidateExtension(
            String fileName
    ) {
        int lastDotIndex = fileName.lastIndexOf('.');

        if (
                lastDotIndex < 0
                        || lastDotIndex == fileName.length() - 1
        ) {
            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "The uploaded file must have a valid extension"
            );
        }

        String extension = fileName
                .substring(lastDotIndex + 1)
                .toLowerCase(Locale.ROOT);

        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Only PDF, JPG, JPEG and PNG files are allowed"
            );
        }

        return extension;
    }

    private void validatePathInsideUploadDirectory(
            Path filePath
    ) {
        if (!filePath.startsWith(uploadDirectory)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid medical record file path"
            );
        }
    }

    private String normalizeContentType(
            String contentType
    ) {
        if (contentType == null || contentType.isBlank()) {
            return "application/octet-stream";
        }

        return contentType;
    }
}