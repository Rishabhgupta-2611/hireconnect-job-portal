package com.hireconnect.profile.service;

import com.hireconnect.profile.exception.StorageException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
public class FileStorageService {

    private final Path uploadRoot;

    public FileStorageService(@Value("${app.storage.upload-dir:uploads}") String uploadDir) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public StoredFile storeResume(UUID userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Resume file is required");
        }

        String contentType = file.getContentType() == null ? "" : file.getContentType();
        String originalFilename = StringUtils.cleanPath(file.getOriginalFilename() == null ? "resume" : file.getOriginalFilename());

        boolean isPdf = contentType.contains("pdf") || originalFilename.toLowerCase().endsWith(".pdf");
        if (!isPdf) {
            throw new IllegalArgumentException("Only PDF files are accepted for resume upload");
        }

        if (originalFilename.contains("..")) {
            throw new IllegalArgumentException("Invalid file name");
        }

        String storedFilename = UUID.randomUUID() + "-" + originalFilename.replaceAll("[^A-Za-z0-9._-]", "_");
        Path userDirectory = uploadRoot.resolve("resumes").resolve(userId.toString());
        Path destination = userDirectory.resolve(storedFilename);

        try {
            Files.createDirectories(userDirectory);
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new StorageException("Failed to store resume file", ex);
        }

        // Return an API-routed URL so the frontend reaches the backend via API gateway,
        // not the Angular dev server (which would cause "Cannot GET /uploads/...")
        return new StoredFile(
                originalFilename,
                "/api/v1/profiles/resumes/" + userId + "/" + storedFilename
        );
    }

    /**
     * Load a resume file as a Spring Resource for serving via controller.
     */
    public Resource loadResumeAsResource(String userId, String filename) {
        try {
            Path filePath = uploadRoot.resolve("resumes").resolve(userId).resolve(filename).normalize();

            // Security: ensure the resolved path stays within the upload root
            if (!filePath.startsWith(uploadRoot)) {
                throw new StorageException("Cannot access file outside of upload directory");
            }

            Resource resource = new UrlResource(filePath.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new StorageException("Resume file not found: " + filename);
            }
        } catch (MalformedURLException ex) {
            throw new StorageException("Resume file not found: " + filename, ex);
        }
    }

    public record StoredFile(String originalFilename, String publicUrl) {
    }
}
