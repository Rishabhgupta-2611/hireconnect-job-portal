package com.hireconnect.web.service.imp;

import com.hireconnect.web.dto.AdminUserDto;
import com.hireconnect.web.dto.AnalyticsDto;
import com.hireconnect.web.dto.JobDto;
import com.hireconnect.web.dto.SubscriptionDto;
import com.hireconnect.web.service.ReportService;
import lombok.SneakyThrows;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class ReportServiceImp implements ReportService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm");

    @Override
    @SneakyThrows
    public byte[] exportPlatformReport(
            AnalyticsDto analytics,
            List<AdminUserDto> users,
            List<JobDto> jobs,
            List<SubscriptionDto> subscriptions
    ) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            List<String> lines = buildReportLines(analytics, users, jobs, subscriptions);

            try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
                contentStream.beginText();
                contentStream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 16);
                contentStream.setLeading(16f);
                contentStream.newLineAtOffset(50, 780);
                contentStream.showText("HireConnect Platform Report");
                contentStream.newLine();
                contentStream.newLine();
                contentStream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                for (String line : lines) {
                    contentStream.showText(line);
                    contentStream.newLine();
                }
                contentStream.endText();
            }

            document.save(outputStream);
            return outputStream.toByteArray();
        }
    }

    private List<String> buildReportLines(
            AnalyticsDto analytics,
            List<AdminUserDto> users,
            List<JobDto> jobs,
            List<SubscriptionDto> subscriptions
    ) {
        List<String> lines = new ArrayList<>();
        lines.add("Generated: " + DATE_TIME_FORMATTER.format(LocalDateTime.now()));
        lines.add("");
        lines.add("Summary");
        lines.add("Users: " + users.size());
        lines.add("Visible jobs: " + jobs.size());
        lines.add("Subscriptions: " + subscriptions.size());
        lines.add("Applications: " + safeLong(analytics.getTotalApplications()));
        lines.add("Shortlisted: " + safeLong(analytics.getShortlistedCount()));
        lines.add("Offers sent: " + safeLong(analytics.getOfferedCount()));
        lines.add("Rejected: " + safeLong(analytics.getRejectedCount()));
        lines.add("");
        lines.add("Top categories");

        if (analytics.getTopJobCategories() == null || analytics.getTopJobCategories().isEmpty()) {
            lines.add("No category data available.");
        } else {
            analytics.getTopJobCategories().forEach(
                    (category, count) -> lines.add(category + ": " + count)
            );
        }

        return lines;
    }

    private long safeLong(Long value) {
        return value == null ? 0L : value;
    }
}
