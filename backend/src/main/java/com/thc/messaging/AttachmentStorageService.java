package com.thc.messaging;

import com.thc.exception.BadRequestException;
import com.thc.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.UUID;

@Service
public class AttachmentStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".pdf", ".png", ".jpg", ".jpeg", ".webp", ".txt");
    private static final long MAX_BYTES = 10L * 1024 * 1024;

    private final Path uploadRoot;

    public AttachmentStorageService(@Value("${app.storage.upload-dir:./uploads}") String uploadDir) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public StoredAttachment store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Attachment file cannot be empty");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("Attachment exceeds maximum size of 10 MB");
        }

        String originalName = file.getOriginalFilename() != null
                ? Paths.get(file.getOriginalFilename()).getFileName().toString()
                : "attachment.bin";
        String sanitized = originalName.replaceAll("[^a-zA-Z0-9._-]", "_");
        String ext = extractExtension(sanitized);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BadRequestException("Unsupported file type. Allowed: PDF, PNG, JPG, WEBP, TXT");
        }

        String storageKey = UUID.randomUUID() + "_" + sanitized;
        try {
            Files.createDirectories(uploadRoot);
            Path target = uploadRoot.resolve(storageKey).normalize();
            if (!target.startsWith(uploadRoot)) {
                throw new BadRequestException("Invalid attachment path");
            }
            Files.write(target, file.getBytes());
            String mime = file.getContentType() != null ? file.getContentType() : "application/octet-stream";
            return new StoredAttachment(sanitized, mime, file.getSize(), storageKey);
        } catch (IOException ex) {
            throw new BadRequestException("Failed to store attachment: " + ex.getMessage());
        }
    }

    public byte[] load(String storageKey) {
        try {
            Path target = uploadRoot.resolve(storageKey).normalize();
            if (!target.startsWith(uploadRoot) || !Files.exists(target)) {
                throw new ResourceNotFoundException("Attachment file not found");
            }
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new ResourceNotFoundException("Unable to read attachment");
        }
    }

    private String extractExtension(String name) {
        int idx = name.lastIndexOf('.');
        if (idx < 0) {
            return "";
        }
        return name.substring(idx).toLowerCase();
    }

    public record StoredAttachment(String originalName, String mimeType, long size, String storageKey) {
    }
}
