package com.automation;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.aventstack.extentreports.reporter.configuration.Theme;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.FileOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;

public class FailOnlyStatusChecker {

    public static void runAudit(List<String> testUrls) {
        try {
            // Ensure directories exist
            SitemapUtils.ensureOutputsDirectory();
            SitemapUtils.ensureReportsDirectory();

            if (testUrls.isEmpty()) {
                System.out.println("❌ No URLs provided for status code audit.");
                return;
            }

            String timestamp = ReportManager.getInstance().getTimestamp();
            String excelFilePath = "outputs/Failed_URLs_Report_" + timestamp + ".xlsx";
            String reportPath = "reports/Failed_Status_ExtentReport_" + timestamp + ".html";

            // Initialize individual URL Status ExtentReport
            ExtentSparkReporter sparkReporter = new ExtentSparkReporter(reportPath);
            sparkReporter.config().setTheme(Theme.STANDARD);
            sparkReporter.config().setDocumentTitle("Failed URLs Report - FAIL ONLY");
            sparkReporter.config().setReportName("Broken Links & Status Code Issues Analysis");

            ExtentReports statusExtent = new ExtentReports();
            statusExtent.attachReporter(sparkReporter);
            statusExtent.setSystemInfo("Audit Type", "Failed URLs & Broken Links Analysis (Fail-Only)");
            statusExtent.setSystemInfo("Total URLs", String.valueOf(testUrls.size()));

            Workbook workbook = new XSSFWorkbook();
            Sheet failedSheet = workbook.createSheet("Failed URLs");
            Sheet summarySheet = workbook.createSheet("Failure Summary");

            // Header Row for failed URLs with enhanced information
            Row headerRow = failedSheet.createRow(0);
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_RED.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            String[] headers = {"Failed URL", "HTTP Status Code", "Status Description", "Issue Category", 
                "Severity Level", "Response Time (ms)", "Recommendations", "Retry Attempts"};

            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            int totalUrls = testUrls.size();
            int failedUrls = 0;
            int criticalFailures = 0;
            int timeoutUrls = 0;
            Map<String, Integer> failureCategories = new HashMap<>();
            List<URLStatus> allStatuses = new ArrayList<>();

            System.out.println("💔 Starting broken link & status audit for " + totalUrls + " URL(s) - FAIL-ONLY REPORTING");

            // Create master report entry
            ExtentTest masterStatusTest = ReportManager.getInstance().createTest(
                "💔 Broken Link & Status Code Audit", "Fail-only analysis of HTTP status codes for " + totalUrls + " URL(s)");

            int processedCount = 0;
            int rowNum = 1;

            for (String pageUrl : testUrls) {
                processedCount++;
                URLStatus urlStatus = checkUrlWithDetails(pageUrl, processedCount, totalUrls);
                allStatuses.add(urlStatus);

                // FAIL-ONLY REPORTING: Only include failed/problematic URLs
                if (urlStatus.isFailed()) {
                    failedUrls++;

                    String category = categorizeFailure(urlStatus.getStatusCode());
                    failureCategories.put(category, failureCategories.getOrDefault(category, 0) + 1);

                    if (urlStatus.getStatusCode() == -1) {
                        timeoutUrls++;
                    }

                    if (urlStatus.getSeverity().equals("CRITICAL")) {
                        criticalFailures++;
                    }

                    ExtentTest pageTest = statusExtent.createTest("FAILED: " + SitemapUtils.truncateText(pageUrl, 50), 
                        "Status check failed for: " + pageUrl);

                    // Write to Excel with enhanced details
                    Row row = failedSheet.createRow(rowNum++);
                    row.createCell(0).setCellValue(pageUrl);
                    row.createCell(1).setCellValue(urlStatus.getStatusCode());
                    row.createCell(2).setCellValue(urlStatus.getStatusDescription());
                    row.createCell(3).setCellValue(category);
                    row.createCell(4).setCellValue(urlStatus.getSeverity());
                    row.createCell(5).setCellValue(urlStatus.getResponseTime());
                    row.createCell(6).setCellValue(urlStatus.getRecommendation());
                    row.createCell(7).setCellValue(urlStatus.getRetryAttempts());

                    // Apply color coding based on severity
                    CellStyle cellStyle = workbook.createCellStyle();
                    if (urlStatus.getSeverity().equals("CRITICAL")) {
                        cellStyle.setFillForegroundColor(IndexedColors.RED.getIndex());
                        pageTest.fail("❌ CRITICAL: " + urlStatus.getStatusCode() + " - " + urlStatus.getStatusDescription());
                    } else if (urlStatus.getSeverity().equals("HIGH")) {
                        cellStyle.setFillForegroundColor(IndexedColors.ORANGE.getIndex());
                        pageTest.warning("⚠️ HIGH: " + urlStatus.getStatusCode() + " - " + urlStatus.getStatusDescription());
                    } else {
                        cellStyle.setFillForegroundColor(IndexedColors.YELLOW.getIndex());
                        pageTest.info("ℹ️ MEDIUM: " + urlStatus.getStatusCode() + " - " + urlStatus.getStatusDescription());
                    }
                    cellStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

                    for (int i = 0; i < headers.length; i++) {
                        if (row.getCell(i) != null) {
                            row.getCell(i).setCellStyle(cellStyle);
                        }
                    }

                    // Add detailed information to ExtentReport
                    pageTest.info("📍 Response Time: " + urlStatus.getResponseTime() + "ms");
                    pageTest.info("🔄 Retry Attempts: " + urlStatus.getRetryAttempts());
                    pageTest.info("💡 Recommendation: " + urlStatus.getRecommendation());

                    // Console feedback for failed URLs only
                    System.out.println("💔 FAILED (" + processedCount + "/" + totalUrls + "): " + 
                        urlStatus.getStatusCode() + " - " + pageUrl);
                }
            }

            // Create summary sheet
            createFailureSummary(summarySheet, totalUrls, failedUrls, criticalFailures, timeoutUrls, 
                failureCategories, workbook);

            // Auto-size columns
            for (int i = 0; i < headers.length; i++) {
                failedSheet.autoSizeColumn(i);
            }

            // Update master report with fail-only summary
            masterStatusTest.info("**Broken Link & Status Audit Summary (FAIL-ONLY):**");
            masterStatusTest.info("• Total URLs processed: " + totalUrls);
            masterStatusTest.info("• Failed URLs: " + failedUrls + " (" + Math.round((failedUrls * 100.0) / totalUrls) + "%)");
            masterStatusTest.info("• Critical failures: " + criticalFailures);
            masterStatusTest.info("• Connection timeouts: " + timeoutUrls);
            masterStatusTest.info("• Success rate: " + Math.round(((totalUrls - failedUrls) * 100.0) / totalUrls) + "%");

            if (!failureCategories.isEmpty()) {
                masterStatusTest.info("**Failure Categories:**");
                failureCategories.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .forEach(entry -> masterStatusTest.info("• " + entry.getKey() + ": " + entry.getValue() + " failures"));
            }

            if (failedUrls == 0) {
                masterStatusTest.pass("🎉 All URLs are accessible (no failures found)!");
            } else if (criticalFailures > (failedUrls * 0.5)) {
                masterStatusTest.fail("❌ High number of critical URL failures (" + criticalFailures + "/" + failedUrls + ")");
            } else {
                masterStatusTest.warning("⚠️ " + failedUrls + " URLs failed out of " + totalUrls + " tested");
            }

            // Save Excel
            try (FileOutputStream fileOut = new FileOutputStream(excelFilePath)) {
                workbook.write(fileOut);
                System.out.println("\n✅ Broken link & status audit completed!");
                System.out.println("📊 Total URLs tested: " + totalUrls);
                System.out.println("📊 Failed URLs: " + failedUrls + " (" + Math.round((failedUrls * 100.0) / totalUrls) + "%)");
                System.out.println("📊 FAIL-ONLY Excel report: " + excelFilePath);
                System.out.println("📊 Enhanced ExtentReport: " + reportPath);
            }

            workbook.close();
            statusExtent.flush();

        } catch (Exception e) {
            System.err.println("❌ Error during broken link audit: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static URLStatus checkUrlWithDetails(String urlStr, int current, int total) {
        URLStatus status = new URLStatus(urlStr);
        long startTime = System.currentTimeMillis();

        int maxRetries = 3;
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                URL url = new URL(urlStr);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(15000);
                conn.setInstanceFollowRedirects(true);

                // Set user agent to avoid blocking
                conn.setRequestProperty("User-Agent", 
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Enhanced Site Audit Suite v2.1");

                conn.connect();
                int responseCode = conn.getResponseCode();
                long responseTime = System.currentTimeMillis() - startTime;

                status.setStatusCode(responseCode);
                status.setStatusDescription(getEnhancedStatusDescription(responseCode));
                status.setResponseTime(responseTime);
                status.setRetryAttempts(attempt);

                // Determine if this is considered a failure
                if (responseCode >= 400 || responseCode == -1) {
                    status.setFailed(true);
                    status.setSeverity(getSeverityLevel(responseCode));
                    status.setRecommendation(getRecommendationForStatus(responseCode));
                } else if (responseCode >= 300 && responseCode < 400) {
                    // Redirects are warnings, not failures for this fail-only audit
                    // But we might still want to report excessive redirects
                    if (attempt > 1) {
                        status.setFailed(true);
                        status.setSeverity("MEDIUM");
                        status.setRecommendation("Multiple redirects detected - consider direct linking");
                    }
                }

                break; // Success, exit retry loop

            } catch (Exception e) {
                status.setRetryAttempts(attempt);
                if (attempt == maxRetries) {
                    // Final attempt failed
                    status.setStatusCode(-1);
                    status.setStatusDescription("Connection Error: " + e.getMessage());
                    status.setResponseTime(System.currentTimeMillis() - startTime);
                    status.setFailed(true);
                    status.setSeverity("CRITICAL");
                    status.setRecommendation("Check URL accessibility, DNS resolution, and network connectivity");
                }

                // Wait before retry
                if (attempt < maxRetries) {
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }

        return status;
    }

    private static String categorizeFailure(int statusCode) {
        if (statusCode == -1) return "CONNECTION_FAILURE";
        if (statusCode == 404) return "NOT_FOUND";
        if (statusCode == 403) return "ACCESS_DENIED";
        if (statusCode == 401) return "UNAUTHORIZED";
        if (statusCode >= 500) return "SERVER_ERROR";
        if (statusCode >= 400) return "CLIENT_ERROR";
        return "OTHER_FAILURE";
    }

    private static String getSeverityLevel(int statusCode) {
        if (statusCode == -1 || statusCode >= 500) return "CRITICAL";
        if (statusCode == 404 || statusCode == 403) return "HIGH";
        if (statusCode >= 400) return "MEDIUM";
        return "LOW";
    }

    private static String getRecommendationForStatus(int statusCode) {
        switch (statusCode) {
            case -1: return "Check network connectivity and DNS resolution";
            case 404: return "Verify URL is correct and resource exists on server";
            case 403: return "Check file permissions and access restrictions";
            case 401: return "Verify authentication credentials and access rights";
            case 500: return "Contact server administrator - internal server error";
            case 502: return "Check server configuration - bad gateway error";
            case 503: return "Server temporarily unavailable - try again later";
            default: return "Review server response and HTTP status code meaning";
        }
    }

    private static String getEnhancedStatusDescription(int statusCode) {
        switch (statusCode) {
            case 200: return "OK";
            case 201: return "Created";
            case 204: return "No Content";
            case 301: return "Moved Permanently";
            case 302: return "Found (Temporary Redirect)";
            case 304: return "Not Modified";
            case 400: return "Bad Request";
            case 401: return "Unauthorized";
            case 403: return "Forbidden";
            case 404: return "Not Found";
            case 405: return "Method Not Allowed";
            case 408: return "Request Timeout";
            case 429: return "Too Many Requests";
            case 500: return "Internal Server Error";
            case 502: return "Bad Gateway";
            case 503: return "Service Unavailable";
            case 504: return "Gateway Timeout";
            case -1: return "Connection Error";
            default: return "HTTP " + statusCode;
        }
    }

    private static void createFailureSummary(Sheet sheet, int totalUrls, int failedUrls, int criticalFailures, 
                                           int timeoutUrls, Map<String, Integer> categories, Workbook workbook) {
        // Create summary header
        Row headerRow = sheet.createRow(0);
        CellStyle headerStyle = workbook.createCellStyle();
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerStyle.setFont(headerFont);
        headerStyle.setFillForegroundColor(IndexedColors.LIGHT_BLUE.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

        String[] headers = {"Metric", "Count", "Percentage", "Status"};
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }

        // Add summary data
        int rowNum = 1;
        String[][] summaryData = {
            {"Total URLs Tested", String.valueOf(totalUrls), "100%", "INFO"},
            {"Failed URLs", String.valueOf(failedUrls), Math.round((failedUrls * 100.0) / totalUrls) + "%", 
             failedUrls > 0 ? "WARNING" : "PASS"},
            {"Successful URLs", String.valueOf(totalUrls - failedUrls), 
             Math.round(((totalUrls - failedUrls) * 100.0) / totalUrls) + "%", "PASS"},
            {"Critical Failures", String.valueOf(criticalFailures), 
             failedUrls > 0 ? Math.round((criticalFailures * 100.0) / failedUrls) + "%" : "0%", 
             criticalFailures > 0 ? "CRITICAL" : "PASS"},
            {"Connection Timeouts", String.valueOf(timeoutUrls), 
             totalUrls > 0 ? Math.round((timeoutUrls * 100.0) / totalUrls) + "%" : "0%", 
             timeoutUrls > 0 ? "WARNING" : "PASS"}
        };

        for (String[] data : summaryData) {
            Row row = sheet.createRow(rowNum++);
            for (int i = 0; i < data.length; i++) {
                row.createCell(i).setCellValue(data[i]);
            }
        }

        // Add category breakdown if failures exist
        if (!categories.isEmpty()) {
            rowNum += 2; // Add spacing
            Row categoryHeaderRow = sheet.createRow(rowNum++);
            categoryHeaderRow.createCell(0).setCellValue("Failure Category");
            categoryHeaderRow.createCell(1).setCellValue("Count");
            categoryHeaderRow.createCell(2).setCellValue("Percentage of Failures");

            for (Map.Entry<String, Integer> entry : categories.entrySet()) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(entry.getKey());
                row.createCell(1).setCellValue(entry.getValue());
                row.createCell(2).setCellValue(Math.round((entry.getValue() * 100.0) / failedUrls) + "%");
            }
        }

        // Auto-size columns
        for (int i = 0; i < 4; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    // Inner class for URL status tracking
    private static class URLStatus {
        private String url;
        private int statusCode;
        private String statusDescription;
        private long responseTime;
        private int retryAttempts;
        private boolean failed = false;
        private String severity;
        private String recommendation;

        public URLStatus(String url) {
            this.url = url;
        }

        // Getters and setters
        public String getUrl() { return url; }
        public int getStatusCode() { return statusCode; }
        public void setStatusCode(int statusCode) { this.statusCode = statusCode; }

        public String getStatusDescription() { return statusDescription; }
        public void setStatusDescription(String statusDescription) { this.statusDescription = statusDescription; }

        public long getResponseTime() { return responseTime; }
        public void setResponseTime(long responseTime) { this.responseTime = responseTime; }

        public int getRetryAttempts() { return retryAttempts; }
        public void setRetryAttempts(int retryAttempts) { this.retryAttempts = retryAttempts; }

        public boolean isFailed() { return failed; }
        public void setFailed(boolean failed) { this.failed = failed; }

        public String getSeverity() { return severity; }
        public void setSeverity(String severity) { this.severity = severity; }

        public String getRecommendation() { return recommendation; }
        public void setRecommendation(String recommendation) { this.recommendation = recommendation; }
    }
}