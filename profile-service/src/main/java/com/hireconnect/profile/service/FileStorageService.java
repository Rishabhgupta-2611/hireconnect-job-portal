package com.hireconnect.profile.service;

import com.hireconnect.profile.exception.StorageException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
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

        String originalFilename = StringUtils.cleanPath(file.getOriginalFilename() == null ? "resume" : file.getOriginalFilename());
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

        return new StoredFile(
                originalFilename,
                "/uploads/resumes/" + userId + "/" + storedFilename
        );
    }

    public record StoredFile(String originalFilename, String publicUrl) {
    }
}
