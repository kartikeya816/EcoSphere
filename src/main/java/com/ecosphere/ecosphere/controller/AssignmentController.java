package com.ecosphere.ecosphere.controller;

import com.ecosphere.ecosphere.entity.Assignment;
import com.ecosphere.ecosphere.entity.Report;
import com.ecosphere.ecosphere.repository.AssignmentRepository;
import com.ecosphere.ecosphere.repository.ReportRepository;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/assignments")
public class AssignmentController {



    private final AssignmentRepository assignmentRepository;
    private final ReportRepository reportRepository;

    public AssignmentController(
            AssignmentRepository assignmentRepository,
            ReportRepository reportRepository) {

        this.assignmentRepository = assignmentRepository;
        this.reportRepository = reportRepository;
    }

    @GetMapping
    public List<Assignment> getAssignments() {
        return assignmentRepository.findAll();
    }

    @PostMapping
    public Assignment createAssignment(
            @RequestBody Assignment assignment) {

        return assignmentRepository.save(assignment);
    }

    @PutMapping("/{id}/status")
    public Assignment updateStatus(
            @PathVariable Integer id,
            @RequestParam String status) {

        Assignment assignment =
                assignmentRepository.findById(id).orElseThrow();

        Report report =
                reportRepository.findById(assignment.getReportId())
                        .orElseThrow();

        // Worker can start the task
        if ("IN_PROGRESS".equals(status)) {

            assignment.setStatus("IN_PROGRESS");
            report.setStatus("IN_PROGRESS");
        }

        /*
         * Worker is NOT allowed to mark the task COMPLETED.
         * Completion will happen only after admin verification.
         */
        if ("COMPLETED".equals(status)) {

            throw new IllegalStateException(
                    "Worker cannot complete an assignment. "
                            + "Submit proof for admin verification."
            );
        }

        Assignment savedAssignment =
                assignmentRepository.save(assignment);

        reportRepository.save(report);

        return savedAssignment;
    }

    /*
     * Worker submits completion for admin verification.
     */
    @PutMapping("/{id}/submit-verification")
    public Assignment submitForVerification(
            @PathVariable Integer id,
            @RequestParam String beforeImagePath,
            @RequestParam String afterImagePath,
            @RequestParam(required = false) String completionNote) {

        Assignment assignment =
                assignmentRepository.findById(id).orElseThrow();

        Report report =
                reportRepository.findById(assignment.getReportId())
                        .orElseThrow();

        if (!"IN_PROGRESS".equals(assignment.getStatus())) {
            throw new IllegalStateException(
                    "Assignment must be IN_PROGRESS before submitting verification."
            );
        }

        if (beforeImagePath == null || beforeImagePath.isBlank()) {
            throw new IllegalArgumentException(
                    "Before image is required."
            );
        }

        if (afterImagePath == null || afterImagePath.isBlank()) {
            throw new IllegalArgumentException(
                    "After image is required."
            );
        }

        assignment.setBeforeImagePath(beforeImagePath);
        assignment.setAfterImagePath(afterImagePath);
        assignment.setCompletionNote(completionNote);
        assignment.setSubmittedAt(LocalDateTime.now());

        assignment.setStatus("PENDING_VERIFICATION");

        // Report remains active in admin dashboard.
        report.setStatus("PENDING_VERIFICATION");

        Assignment savedAssignment =
                assignmentRepository.save(assignment);

        reportRepository.save(report);

        return savedAssignment;
    }

    @GetMapping("/worker/{workerId}")
    public List<Assignment> getWorkerAssignments(
            @PathVariable Integer workerId) {

        return assignmentRepository.findByWorkerId(workerId)
                .stream()
                .filter(a -> !"COMPLETED".equals(a.getStatus()))
                .toList();
    }

    @GetMapping("/{id}/report")
    public Report getAssignmentReport(@PathVariable Integer id) {

        Assignment assignment =
                assignmentRepository.findById(id).orElseThrow();

        return reportRepository.findById(assignment.getReportId())
                .orElseThrow();
    }

    @PutMapping("/{id}/approve")
    public Assignment approveAssignment(
            @PathVariable Integer id) {

        Assignment assignment =
                assignmentRepository.findById(id).orElseThrow();

        Report report =
                reportRepository.findById(assignment.getReportId())
                        .orElseThrow();

        if (!"PENDING_VERIFICATION".equals(assignment.getStatus())) {
            throw new IllegalStateException(
                    "Only assignments pending verification can be approved."
            );
        }

        assignment.setStatus("COMPLETED");
        report.setStatus("COMPLETED");

        Assignment savedAssignment =
                assignmentRepository.save(assignment);

        reportRepository.save(report);

        return savedAssignment;
    }

    @PutMapping("/{id}/reject")
    public Assignment rejectAssignment(
            @PathVariable Integer id) {

        Assignment assignment =
                assignmentRepository.findById(id).orElseThrow();

        Report report =
                reportRepository.findById(assignment.getReportId())
                        .orElseThrow();

        if (!"PENDING_VERIFICATION".equals(assignment.getStatus())) {
            throw new IllegalStateException(
                    "Only assignments pending verification can be rejected."
            );
        }

        assignment.setStatus("WORK_REQUIRED");
        report.setStatus("WORK_REQUIRED");

        Assignment savedAssignment =
                assignmentRepository.save(assignment);

        reportRepository.save(report);

        return savedAssignment;
    }
}