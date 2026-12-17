package com.ecosphere.ecosphere.controller;

import com.ecosphere.ecosphere.entity.Assignment;
import com.ecosphere.ecosphere.entity.Report;
import com.ecosphere.ecosphere.repository.AssignmentRepository;
import com.ecosphere.ecosphere.repository.ReportRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;

@RestController
@RequestMapping("/api/assignments")
public class AssignmentProofController {

    private final AssignmentRepository assignmentRepository;
    private final ReportRepository reportRepository;

    public AssignmentProofController(
            AssignmentRepository assignmentRepository,
            ReportRepository reportRepository) {

        this.assignmentRepository = assignmentRepository;
        this.reportRepository = reportRepository;
    }

    @PostMapping("/{id}/proof")
    public Assignment uploadProof(

            @PathVariable Integer id,
            @RequestParam("beforeImage") MultipartFile beforeImage,
            @RequestParam("afterImage") MultipartFile afterImage,
            @RequestParam(value = "completionNote", required = false)
            String completionNote) throws IOException {

        Assignment assignment =
                assignmentRepository.findById(id).orElseThrow();

        Report report =
                reportRepository.findById(assignment.getReportId())
                        .orElseThrow();

        // Worker must start the task first
        if (!"IN_PROGRESS".equals(assignment.getStatus())) {
            throw new IllegalStateException(
                    "Assignment must be IN_PROGRESS before submitting proof."
            );
        }

        // Both images are mandatory
        if (beforeImage.isEmpty()) {
            throw new IllegalArgumentException(
                    "Before image is required."
            );
        }

        if (afterImage.isEmpty()) {
            throw new IllegalArgumentException(
                    "After image is required."
            );
        }

        // Create proof upload directory
        Path uploadPath = Paths.get("uploads", "proof");

        if (!Files.exists(uploadPath)) {
            Files.createDirectories(uploadPath);
        }

        // Generate unique filenames
        String beforeFileName =
                "assignment_" + id + "_before_" + System.currentTimeMillis()
                        + "_" + beforeImage.getOriginalFilename();

        String afterFileName =
                "assignment_" + id + "_after_" + System.currentTimeMillis()
                        + "_" + afterImage.getOriginalFilename();

        Path beforePath = uploadPath.resolve(beforeFileName);
        Path afterPath = uploadPath.resolve(afterFileName);

        Files.copy(
                beforeImage.getInputStream(),
                beforePath,
                StandardCopyOption.REPLACE_EXISTING
        );

        Files.copy(
                afterImage.getInputStream(),
                afterPath,
                StandardCopyOption.REPLACE_EXISTING
        );

        // Save proof information
        assignment.setBeforeImagePath(
                beforePath.toString()
        );

        assignment.setAfterImagePath(
                afterPath.toString()
        );

        assignment.setCompletionNote(completionNote);

        assignment.setSubmittedAt(
                java.time.LocalDateTime.now()
        );

        // IMPORTANT:
        // Worker submission does NOT mean completed.
        assignment.setStatus("PENDING_VERIFICATION");
        report.setStatus("PENDING_VERIFICATION");

        assignmentRepository.save(assignment);
        reportRepository.save(report);

        return assignment;
    }
}