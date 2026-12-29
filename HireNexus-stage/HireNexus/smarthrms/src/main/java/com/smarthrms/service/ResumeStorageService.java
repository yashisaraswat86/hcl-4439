package com.smarthrms.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.Arrays;
import java.util.UUID;

@Service
public class ResumeStorageService {
    private static final Logger logger = LoggerFactory.getLogger(ResumeStorageService.class);
    private static final int MAX_SIZE = 5 * 1024 * 1024;
    private final S3Client s3Client;
    private final String bucket;
    private final Path uploadDir;

    public ResumeStorageService(S3Client s3Client,
                                @Value("${app.aws.s3.bucket}") String bucket,
                                @Value("${app.resume.upload-dir}") String directory) {
        this.s3Client = s3Client;
        this.bucket = bucket;
        this.uploadDir = Paths.get(directory).toAbsolutePath().normalize();
    }

    public String storeResume(MultipartFile file) {
        if (file == null || file.isEmpty())
            throw new IllegalArgumentException("Resume file cannot be empty");
        if (file.getSize() > MAX_SIZE)
            throw new IllegalArgumentException("Resume size cannot exceed 5 MB");
        if (!"application/pdf".equals(file.getContentType()))
            throw new IllegalArgumentException("Only PDF files are allowed");
        try {
            byte[] bytes = file.getBytes();
            if (bytes.length > MAX_SIZE || bytes.length < 5 ||
                    !Arrays.equals(Arrays.copyOf(bytes, 5), new byte[]{'%', 'P', 'D', 'F', '-'}))
                throw new IllegalArgumentException("Invalid PDF file");
            String key = "resumes/" + UUID.randomUUID() + ".pdf";
            s3Client.putObject(PutObjectRequest.builder().bucket(bucket).key(key)
                            .contentType("application/pdf").serverSideEncryption(ServerSideEncryption.AES256).build(),
                    RequestBody.fromBytes(bytes));
            return key;
        } catch (IOException | SdkException e) {
            logger.error("Resume upload failed", e);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Unable to store resume");
        }
    }

    public Resource loadResume(String filename) {
        if (filename == null || filename.isBlank())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not uploaded");
        if (!filename.startsWith("resumes/")) {
            Path path = legacyPath(filename);
            try {
                if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || !Files.isReadable(path))
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume file not found");
                return new UrlResource(path.toUri());
            } catch (IOException e) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Unable to read resume");
            }
        }
        validateKey(filename);
        try (var stream = s3Client.getObject(GetObjectRequest.builder().bucket(bucket).key(filename).build())) {
            byte[] bytes = stream.readNBytes(MAX_SIZE + 1);
            if (bytes.length > MAX_SIZE)
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Stored resume exceeds size limit");
            return new ByteArrayResource(bytes);
        } catch (S3Exception e) {
            if (e.statusCode() == 404)
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume file not found");
            logger.error("S3 resume retrieval failed", e);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Unable to retrieve resume");
        } catch (IOException | SdkException e) {
            logger.error("Resume retrieval failed", e);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Unable to retrieve resume");
        }
    }

    public void deleteResume(String filename) {
        if (filename == null || filename.isBlank()) return;
        try {
            if (filename.startsWith("resumes/")) {
                validateKey(filename);
                s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(filename).build());
            } else {
                Files.deleteIfExists(legacyPath(filename));
            }
        } catch (IOException | SdkException | IllegalArgumentException e) {
            logger.error("Resume cleanup failed for {}", filename, e);
        }
    }

    private void validateKey(String key) {
        if (!key.matches("resumes/[0-9a-fA-F-]{36}\\.pdf"))
            throw new IllegalArgumentException("Invalid resume key");
    }

    private Path legacyPath(String filename) {
        if (!filename.matches("[0-9a-fA-F-]{36}\\.pdf"))
            throw new IllegalArgumentException("Invalid legacy resume filename");
        return uploadDir.resolve(filename).normalize();
    }
}