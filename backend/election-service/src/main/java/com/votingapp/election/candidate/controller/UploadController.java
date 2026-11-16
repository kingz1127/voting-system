package com.votingapp.election.candidate.controller;

import com.votingapp.election.security.RequestContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/uploads")
@Tag(name = "Uploads", description = "File uploads")
public class UploadController {

    @Value("${app.uploads.dir:./uploads/candidate-photos}")
    private String uploadDir;

    @Value("${app.uploads.public-base:http://localhost:8080/uploads/candidate-photos}")
    private String publicBase;

    @PostMapping(path = "/candidate-photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a candidate portrait")
    public Map<String, String> uploadCandidatePhoto(@RequestParam("file") MultipartFile file) throws IOException {
        RequestContext.requirePrincipal();

        if (file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }

        String contentType = file.getContentType();
        if (contentType == null) {
            throw new IllegalArgumentException("Missing content type");
        }

        String ext = switch (contentType) {
            case "image/png" -> ".png";
            case "image/jpeg", "image/jpg" -> ".jpg";
            case "image/webp" -> ".webp";
            default -> throw new IllegalArgumentException("Only PNG, JPG, or WEBP are allowed");
        };

        if (file.getSize() > 3L * 1024 * 1024) {
            throw new IllegalArgumentException("Image must be under 3MB");
        }

        String filename = UUID.randomUUID() + ext;
        Path target = Paths.get(uploadDir).resolve(filename);
        Files.createDirectories(target.getParent());
        file.transferTo(target);

        return Map.of("url", publicBase + "/" + filename);
    }
}