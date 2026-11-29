package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Dto.ReportsSummaryDto;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;

/** W8-07: the admin report summary as a PDF (OpenPDF). Figures only; no learner names. */
@Component
public class ReportsPdfRenderer {

    public byte[] render(ReportsSummaryDto summary, LearningAnalyticsService.Analytics analytics) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();
            Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
            Font heading = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
            doc.add(new Paragraph("LearnSphere report — " + LocalDate.now(), title));

            doc.add(new Paragraph("Summary", heading));
            PdfPTable kpis = new PdfPTable(2);
            kpis.addCell("Users");
            kpis.addCell(String.valueOf(summary.getTotalUsers()));
            kpis.addCell("Courses");
            kpis.addCell(String.valueOf(summary.getTotalCourses()));
            kpis.addCell("Revenue (INR, successful payments)");
            kpis.addCell(summary.getTotalRevenue().toPlainString());
            kpis.addCell("Enrolments (LIVE courses)");
            kpis.addCell(String.valueOf(analytics.enrolments()));
            kpis.addCell("Completion rate");
            kpis.addCell(analytics.completionRate() + " %");
            kpis.addCell("Learners at risk");
            kpis.addCell(String.valueOf(analytics.atRisk().size()));
            kpis.addCell("Flagged content pending");
            kpis.addCell(String.valueOf(summary.getFlaggedContentPending()));
            doc.add(kpis);

            doc.add(new Paragraph("Monthly revenue", heading));
            PdfPTable months = new PdfPTable(3);
            months.addCell("Month");
            months.addCell("Amount (INR)");
            months.addCell("Payments");
            analytics.monthlyRevenue().forEach(m -> {
                months.addCell(m.month());
                months.addCell(m.amount().toPlainString());
                months.addCell(String.valueOf(m.payments()));
            });
            doc.add(months);

            doc.add(new Paragraph("Course performance (top 20 by enrolments)", heading));
            PdfPTable courses = new PdfPTable(4);
            courses.addCell("Course");
            courses.addCell("Enrolments");
            courses.addCell("Completion %");
            courses.addCell("Revenue (INR)");
            analytics.courses().stream().limit(20).forEach(c -> {
                courses.addCell(c.title());
                courses.addCell(String.valueOf(c.enrolments()));
                courses.addCell(String.valueOf(c.completionRate()));
                courses.addCell(c.revenue().toPlainString());
            });
            doc.add(courses);
        } catch (DocumentException e) {
            throw new IllegalStateException("Could not render the report PDF", e);
        } finally {
            doc.close();
        }
        return out.toByteArray();
    }
}
