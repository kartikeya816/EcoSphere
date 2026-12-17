package com.ecosphere.ecosphere.controller;

import com.ecosphere.ecosphere.entity.Report;
import com.ecosphere.ecosphere.repository.ReportRepository;
import com.ecosphere.ecosphere.service.OpenAIService;
import jakarta.transaction.Transactional;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/reports")
public class FileUploadController {
    private static final long MAX_IMAGE_SIZE = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/gif", "image/bmp", "image/webp");
    private static final Set<String> ALLOWED_CATEGORIES = Set.of("Plastic", "Paper", "Glass", "Metal", "Organic", "E-waste", "Other");
    private static final Path UPLOAD_DIRECTORY = Path.of("uploads").toAbsolutePath().normalize();

    private final OpenAIService openAIService;
    private final ReportRepository reportRepository;

    public FileUploadController(OpenAIService openAIService, ReportRepository reportRepository) {
        this.openAIService = openAIService;
        this.reportRepository = reportRepository;
    }

    @PostMapping("/upload")
    @Transactional
    public ResponseEntity<String> uploadImage(
            @RequestParam("image") MultipartFile image,
            @RequestParam("location") String location,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "latitude", required = false) Double latitude,
            @RequestParam(value = "longitude", required = false) Double longitude,
            @RequestParam(value = "wasteType", required = false) String manualWasteType) {

        Path savedFile = null;
        try {
            validateUpload(image, location, latitude, longitude, manualWasteType);
            byte[] imageData = image.getBytes();
            String imageHash = generateImageHash(imageData);

            var existing = reportRepository.findByImageHash(imageHash);
            if (existing.isPresent()) {
                return ResponseEntity.status(409).body("Possible duplicate report detected. This exact image was already submitted. Tracking code: " + existing.get().getHashCode());
            }

            Files.createDirectories(UPLOAD_DIRECTORY);
            savedFile = UPLOAD_DIRECTORY.resolve(UUID.randomUUID() + extensionFor(detectImageType(imageData))).normalize();
            if (!savedFile.startsWith(UPLOAD_DIRECTORY)) throw new IllegalArgumentException("Invalid upload path.");
            Files.copy(image.getInputStream(), savedFile, StandardCopyOption.REPLACE_EXISTING);

            OpenAIService.ClassificationResult classification = openAIService.classifyWasteWithFallback(savedFile.toString(), manualWasteType);

            Report report = new Report();
            String trackingCode = "EC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
            report.setImageHash(imageHash);
            report.setHashCode(trackingCode);
            report.setUserId(1); // Preserves the existing anonymous citizen-report flow.
            report.setImagePath(savedFile.toString());
            report.setWasteType(classification.category());
            report.setLocation(location.trim());
            report.setDescription(description == null ? "" : description.trim());
            report.setLatitude(latitude);
            report.setLongitude(longitude);

            // Semantic duplicate detection is optional and cannot block report submission.
            if (latitude != null && longitude != null) {
                for (Report old : reportRepository.findAll()) {
                    if (old.getLatitude() == null || old.getLongitude() == null || old.getImagePath() == null) continue;
                    double distance = calculateDistance(latitude, longitude, old.getLatitude(), old.getLongitude());
                    if (distance > 100) continue;
                    String comparison = openAIService.compareWasteImages(savedFile.toString(), old.getImagePath(),
                            location, old.getLocation(), description, old.getDescription());
                    int similarity = extractSimilarity(comparison);
                    if (similarity >= 70) {
                        report.setDuplicateOfReportId(old.getId());
                        report.setDuplicateConfidence(similarity);
                        report.setStatus("POSSIBLE_DUPLICATE");
                        break;
                    }
                }
            }

            reportRepository.save(report);
            String message = switch (classification.source()) {
                case "AI" -> "Waste type detected by AI: " + classification.category();
                case "MANUAL_FALLBACK" -> "Gemini unavailable. Your selected category was saved: " + classification.category();
                default -> "Gemini unavailable. Report saved as Unclassified for admin review.";
            };
            return ResponseEntity.ok("Report created successfully. " + message + " | Classification source: " + classification.source() + " | Your tracking code: " + trackingCode);
        } catch (IllegalArgumentException ex) {
            deleteQuietly(savedFile);
            return ResponseEntity.badRequest().body(ex.getMessage());
        } catch (Exception ex) {
            deleteQuietly(savedFile);
            // Keep internal paths and stack traces out of the public response.
            return ResponseEntity.internalServerError().body("Report could not be saved due to a server error. Please try again.");
        }
    }

    @GetMapping("/image/{fileName:.+}")
    public ResponseEntity<Resource> getImage(@PathVariable String fileName) {
        Path requested = UPLOAD_DIRECTORY.resolve(fileName).normalize();
        if (!requested.startsWith(UPLOAD_DIRECTORY) || !Files.isRegularFile(requested)) return ResponseEntity.notFound().build();
        Resource resource = new FileSystemResource(requested);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + requested.getFileName() + "\"")
                .contentType(mediaTypeFor(requested)).body(resource);
    }

    private void validateUpload(MultipartFile image, String location, Double latitude, Double longitude, String manualWasteType) {
        if (image == null || image.isEmpty()) throw new IllegalArgumentException("Please select an image.");
        if (image.getSize() > MAX_IMAGE_SIZE) throw new IllegalArgumentException("Image size must be 5 MB or less.");
        try {
            String detectedType = detectImageType(image.getBytes());
            if (!ALLOWED_TYPES.contains(detectedType)) {
                throw new IllegalArgumentException("Unsupported image format. Please upload a JPG, PNG, GIF, BMP, or WebP image.");
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("The uploaded image could not be read.");
        }
        if (location == null || location.isBlank()) throw new IllegalArgumentException("Please enter the waste location.");
        if ((latitude == null) != (longitude == null)) throw new IllegalArgumentException("Both GPS coordinates must be supplied together.");
        if (latitude != null && (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)) throw new IllegalArgumentException("Invalid GPS coordinates.");
        if (manualWasteType != null && !manualWasteType.isBlank() && !ALLOWED_CATEGORIES.contains(manualWasteType.trim())) {
            throw new IllegalArgumentException("Invalid waste category selected.");
        }
    }

    private String generateImageHash(byte[] data) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }


    /** Detect the actual file format from its signature instead of trusting the browser MIME type.
     * WebP is intentionally supported here because the JDK ImageIO reader does not decode it by default.
     */
    private String detectImageType(byte[] data) {
        if (data == null || data.length < 12) throw new IllegalArgumentException("The uploaded file is too small or is not a supported image.");
        // JPEG: FF D8 FF
        if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) return "image/jpeg";
        // PNG signature
        if ((data[0] & 0xFF) == 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47) return "image/png";
        // GIF87a / GIF89a
        if (data[0] == 'G' && data[1] == 'I' && data[2] == 'F' && data[3] == '8'
                && (data[4] == '7' || data[4] == '9') && data[5] == 'a') return "image/gif";
        // BMP
        if (data[0] == 'B' && data[1] == 'M') return "image/bmp";
        // WebP: RIFF....WEBP
        if (data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') return "image/webp";
        throw new IllegalArgumentException("Unsupported or invalid image file. Please upload a JPG, PNG, GIF, BMP, or WebP image.");
    }

    private String extensionFor(String type) {
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/gif" -> ".gif";
            case "image/bmp" -> ".bmp";
            case "image/webp" -> ".webp";
            default -> throw new IllegalArgumentException("Unsupported image format.");
        };
    }

    private int extractSimilarity(String text) {
        try {
            for (String line : text.split("\\R")) {
                if (line.trim().toUpperCase(Locale.ROOT).startsWith("SIMILARITY:")) {
                    String digits = line.substring(line.indexOf(':') + 1).trim().replaceAll("[^0-9]", "");
                    return Math.max(0, Math.min(100, Integer.parseInt(digits)));
                }
            }
        } catch (Exception ignored) { }
        return 0;
    }

    private MediaType mediaTypeFor(Path path) {
        try {
            String type = Files.probeContentType(path);
            return type == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(type);
        } catch (Exception ex) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    private void deleteQuietly(Path path) {
        if (path != null) try { Files.deleteIfExists(path); } catch (IOException ignored) { }
    }

    private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        final int earthRadius = 6_371_000;
        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);
        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2) * Math.sin(lonDistance / 2);
        return earthRadius * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
