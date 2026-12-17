
package com.ecosphere.ecosphere.controller;

import com.ecosphere.ecosphere.entity.Report;
import com.ecosphere.ecosphere.repository.ReportRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportRepository reportRepository;

    private static final Set<String> ALLOWED_WASTE_TYPES = Set.of(
            "Plastic",
            "Paper",
            "Glass",
            "Metal",
            "Organic",
            "E-waste",
            "Other",
            "Unclassified"
    );

    public ReportController(ReportRepository reportRepository) {
        this.reportRepository = reportRepository;
    }

    @GetMapping
    public List<Report> getReports() {
        return reportRepository.findAll();
    }

    @PostMapping
    public Report createReport(@RequestBody Report report) {
        return reportRepository.save(report);
    }

    @GetMapping("/track/{hashCode}")
    public Report trackReport(@PathVariable String hashCode) {
        return reportRepository.findByHashCode(hashCode)
                .orElseThrow(() ->
                        new RuntimeException("Report not found"));
    }

    // ADMIN: Correct the waste category of a report
    @PutMapping("/{id}/waste-type")
    public ResponseEntity<?> updateWasteType(
            @PathVariable Integer id,
            @RequestBody Map<String, String> request) {

        Report report = reportRepository.findById(id)
                .orElse(null);

        if (report == null) {
            return ResponseEntity.notFound().build();
        }

        String wasteType = request.get("wasteType");

        if (wasteType == null ||
                !ALLOWED_WASTE_TYPES.contains(wasteType)) {

            return ResponseEntity.badRequest()
                    .body("Invalid waste category.");
        }

        report.setWasteType(wasteType);

        Report updatedReport = reportRepository.save(report);

        return ResponseEntity.ok(updatedReport);
    }
}
