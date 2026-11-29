package com.MOOC.OnlineLearningPlatfrom.Controller;

import com.MOOC.OnlineLearningPlatfrom.Dto.ReportsSummaryDto;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import com.MOOC.OnlineLearningPlatfrom.Service.CsvWriter;
import com.MOOC.OnlineLearningPlatfrom.Service.LearningAnalyticsService;
import com.MOOC.OnlineLearningPlatfrom.Service.ReportsPdfRenderer;
import com.MOOC.OnlineLearningPlatfrom.Service.ReportsService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/**
 * Admin reports (W8-07; spec §4 SCR-53/54). {@code /api/admin/**} is ADMIN-only (SecurityConfig).
 * Every response is {@code private, no-store}; exports come from the ledger and canonical progress.
 */
@RestController
@RequestMapping("/api/admin/reports")
public class ReportsController {

    private static final String NO_STORE = "private, no-store";

    private final ReportsService reportsService;
    private final LearningAnalyticsService analyticsService;
    private final ReportsPdfRenderer pdfRenderer;

    public ReportsController(ReportsService reportsService, LearningAnalyticsService analyticsService,
                             ReportsPdfRenderer pdfRenderer) {
        this.reportsService = reportsService;
        this.analyticsService = analyticsService;
        this.pdfRenderer = pdfRenderer;
    }

    @GetMapping("/summary")
    public ResponseEntity<ReportsSummaryDto> getSummary() {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, NO_STORE).body(reportsService.getSummary());
    }

    /** CSV exports: {@code revenue}, {@code courses}, {@code at-risk}; anything else is 404. */
    @GetMapping("/export/{report}.csv")
    public ResponseEntity<byte[]> exportCsv(@PathVariable String report) {
        LearningAnalyticsService.Analytics a = analyticsService.analytics();
        CsvWriter csv = new CsvWriter();
        switch (report) {
            case "revenue" -> {
                csv.row(List.of("month", "amount_inr", "payments"));
                a.monthlyRevenue().forEach(m -> csv.row(List.of(m.month(), m.amount().toPlainString(), m.payments())));
            }
            case "courses" -> {
                csv.row(List.of("course", "status", "enrolments", "completed", "completion_rate_pct", "revenue_inr"));
                a.courses().forEach(c -> csv.row(List.of(c.title(), c.status(), c.enrolments(), c.completed(),
                        c.completionRate(), c.revenue().toPlainString())));
            }
            case "at-risk" -> {
                csv.row(List.of("learner", "course", "completed_items", "total_items", "enrolled_on"));
                a.atRisk().forEach(r -> csv.row(List.of(r.learner(), r.course(), r.completedItems(), r.totalItems(),
                        r.enrolledOn().toString())));
            }
            default -> throw new ResourceNotFoundException("Unknown report: " + report);
        }
        return download(csv.build().getBytes(StandardCharsets.UTF_8), "learnsphere-" + report + "-" + LocalDate.now() + ".csv",
                new MediaType("text", "csv", StandardCharsets.UTF_8));
    }

    @GetMapping("/export/summary.pdf")
    public ResponseEntity<byte[]> exportPdf() {
        byte[] pdf = pdfRenderer.render(reportsService.getSummary(), analyticsService.analytics());
        return download(pdf, "learnsphere-report-" + LocalDate.now() + ".pdf", MediaType.APPLICATION_PDF);
    }

    private static ResponseEntity<byte[]> download(byte[] body, String filename, MediaType type) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, NO_STORE)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(type)
                .body(body);
    }
}
