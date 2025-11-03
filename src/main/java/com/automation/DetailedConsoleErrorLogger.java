package com.automation;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.aventstack.extentreports.reporter.configuration.Theme;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.logging.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.logging.Level;
import java.text.SimpleDateFormat;
import org.json.JSONObject;

public class DetailedConsoleErrorLogger {

    public static void runAudit(List<String> testUrls) {
        try {
            // Ensure directories exist
            SitemapUtils.ensureOutputsDirectory();
            SitemapUtils.ensureReportsDirectory();

            // Set ChromeDriver path
            System.setProperty("Webdriver.chrome.driver", System.getProperty("user.dir") + "/chromedriver");

            ChromeOptions options = new ChromeOptions();
            options.addArguments("--headless=new");
            options.addArguments("--no-sandbox");
            options.addArguments("--disable-dev-shm-usage");

            LoggingPreferences logs = new LoggingPreferences();
            logs.enable(LogType.BROWSER, Level.ALL);
            logs.enable(LogType.PERFORMANCE, Level.ALL);
            options.setCapability("goog:loggingPrefs", logs);

            WebDriver driver = new ChromeDriver(options);
            driver.manage().window().maximize();

            String timestamp = ReportManager.getInstance().getTimestamp();
            String excelFilePath = "outputs/Detailed_Console_Errors_Report_" + timestamp + ".xlsx";
            String csvFilePath = "outputs/Detailed_Console_Errors_Report_" + timestamp + ".csv";
            String reportPath = "reports/Detailed_Console_Error_ExtentReport_" + timestamp + ".html";

            // Initialize individual Console Error ExtentReport
            ExtentSparkReporter sparkReporter = new ExtentSparkReporter(reportPath);
            sparkReporter.config().setTheme(Theme.STANDARD);
            sparkReporter.config().setDocumentTitle("Detailed Console & Network Errors - FAIL ONLY");
            sparkReporter.config().setReportName("Comprehensive JavaScript & Network Error Analysis");

            ExtentReports consoleExtent = new ExtentReports();
            consoleExtent.attachReporter(sparkReporter);
            consoleExtent.setSystemInfo("Audit Type", "Detailed Console & Network Error Analysis (Fail-Only)");
            consoleExtent.setSystemInfo("Total URLs", String.valueOf(testUrls.size()));

            Workbook workbook = new XSSFWorkbook();
            Sheet errorSheet = workbook.createSheet("Detailed Console Errors");
            Sheet categorySheet = workbook.createSheet("Error Categories");
            Sheet summarySheet = workbook.createSheet("Error Summary");

            // Enhanced header rows for detailed analysis
            createDetailedErrorHeaders(errorSheet, workbook);
            createCategoryHeaders(categorySheet, workbook);
            createSummaryHeaders(summarySheet, workbook);

            List<String[]> errorRecords = new ArrayList<>();
            errorRecords.add(new String[]{"Timestamp", "Page URL", "Error Category", "Error Subcategory", 
                "Severity Level", "Error Message", "Source File", "Line Number", "Stack Trace", 
                "Error Count", "Browser Info", "Recommendations"});

            Map<String, Integer> errorCategories = new HashMap<>();
            Map<String, List<DetailedError>> errorsByPage = new HashMap<>();
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

            System.out.println("🚨 Starting detailed console/network error audit for " + testUrls.size() + " URL(s) - FAIL-ONLY REPORTING");

            // Create master report entry
            ExtentTest masterConsoleTest = ReportManager.getInstance().createTest(
                "🚨 Detailed Console/Network Error Audit", "Comprehensive error analysis with fail-only reporting of " + testUrls.size() + " URL(s)");

            int processedCount = 0;
            int totalErrors = 0;
            int criticalErrors = 0;
            int pagesWithErrors = 0;

            for (String pageUrl : testUrls) {
                processedCount++;
                System.out.println("🚨 Detailed Console Analysis (" + processedCount + "/" + testUrls.size() + "): " + pageUrl);

                List<DetailedError> pageErrors = new ArrayList<>();

                try {
                    driver.get(pageUrl);
                    Thread.sleep(5000); // Allow more time for errors to surface

                    // Analyze console errors in detail
                    List<DetailedError> consoleErrors = analyzeConsoleErrors(driver, pageUrl);
                    pageErrors.addAll(consoleErrors);

                    // Analyze network errors in detail
                    List<DetailedError> networkErrors = analyzeNetworkErrors(driver, pageUrl);
                    pageErrors.addAll(networkErrors);

                    // FAIL-ONLY REPORTING: Only process pages with errors
                    if (!pageErrors.isEmpty()) {
                        pagesWithErrors++;
                        errorsByPage.put(pageUrl, pageErrors);

                        ExtentTest pageTest = consoleExtent.createTest("Console Errors: " + SitemapUtils.truncateText(pageUrl, 50), 
                            "Detailed error analysis for: " + pageUrl);

                        pageTest.warning("⚠️ Found " + pageErrors.size() + " console/network errors on this page");

                        for (DetailedError error : pageErrors) {
                            totalErrors++;

                            // Count error categories
                            errorCategories.put(error.getCategory(), 
                                errorCategories.getOrDefault(error.getCategory(), 0) + 1);

                            if (error.getSeverity().equals("CRITICAL")) {
                                criticalErrors++;
                                pageTest.fail("❌ CRITICAL: " + error.getSubcategory() + " - " + 
                                    SitemapUtils.truncateText(error.getMessage(), 100));
                            } else if (error.getSeverity().equals("HIGH")) {
                                pageTest.warning("⚠️ HIGH: " + error.getSubcategory() + " - " + 
                                    SitemapUtils.truncateText(error.getMessage(), 100));
                            } else {
                                pageTest.info("ℹ️ " + error.getSeverity() + ": " + error.getSubcategory() + " - " + 
                                    SitemapUtils.truncateText(error.getMessage(), 100));
                            }

                            // Add detailed error information
                            pageTest.info("📍 Source: " + (error.getSourceFile() != null ? error.getSourceFile() : "Unknown"));
                            pageTest.info("📍 Line: " + (error.getLineNumber() > 0 ? error.getLineNumber() : "N/A"));
                            pageTest.info("💡 Recommendation: " + error.getRecommendation());

                            // Write to CSV with full details
                            errorRecords.add(new String[]{
                                sdf.format(new Date()),
                                pageUrl,
                                error.getCategory(),
                                error.getSubcategory(),
                                error.getSeverity(),
                                error.getMessage(),
                                error.getSourceFile(),
                                String.valueOf(error.getLineNumber()),
                                error.getStackTrace(),
                                String.valueOf(error.getCount()),
                                "Chrome Headless",
                                error.getRecommendation()
                            });
                        }
                    }

                } catch (Exception e) {
                    System.out.println("❌ Error loading page: " + pageUrl + " - " + e.getMessage());

                    // Log access errors
                    ExtentTest pageTest = consoleExtent.createTest("ACCESS ERROR: " + SitemapUtils.truncateText(pageUrl, 50), 
                        "Failed to access: " + pageUrl);
                    pageTest.fail("❌ CRITICAL ACCESS ERROR: " + e.getMessage());

                    errorRecords.add(new String[]{
                        sdf.format(new Date()), pageUrl, "ACCESS_ERROR", "PAGE_LOAD_FAILURE", "CRITICAL",
                        "Failed to load page: " + e.getMessage(), "N/A", "0", "", "1", "Chrome Headless",
                        "Check URL accessibility, server response, and network connectivity"
                    });

                    totalErrors++;
                    criticalErrors++;
                    pagesWithErrors++;
                }
            }

            driver.quit();

            // Write detailed reports
            writeDetailedErrorsToExcel(errorSheet, errorsByPage, workbook);
            writeCategoryAnalysis(categorySheet, errorCategories, workbook);
            writeSummaryAnalysis(summarySheet, processedCount, pagesWithErrors, totalErrors, criticalErrors, workbook);

            // Update master report with comprehensive summary
            masterConsoleTest.info("**Detailed Console Error Audit Summary (FAIL-ONLY):**");
            masterConsoleTest.info("• Total URLs processed: " + processedCount);
            masterConsoleTest.info("• Pages with console/network errors: " + pagesWithErrors + " (" + 
                Math.round((pagesWithErrors * 100.0) / processedCount) + "%)");
            masterConsoleTest.info("• Total errors found: " + totalErrors);
            masterConsoleTest.info("• Critical errors: " + criticalErrors);
            masterConsoleTest.info("• Error categories identified: " + errorCategories.size());
            masterConsoleTest.info("• Clean pages (no errors): " + (processedCount - pagesWithErrors));

            // Add category breakdown
            if (!errorCategories.isEmpty()) {
                masterConsoleTest.info("**Top Error Categories:**");
                errorCategories.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .limit(5)
                    .forEach(entry -> masterConsoleTest.info("• " + entry.getKey() + ": " + entry.getValue() + " errors"));
            }

            if (totalErrors == 0) {
                masterConsoleTest.pass("🎉 No console or network errors found on any page!");
            } else if (criticalErrors > (totalErrors * 0.3)) {
                masterConsoleTest.fail("❌ High number of critical console/network errors found (" + criticalErrors + ")");
            } else {
                masterConsoleTest.warning("⚠️ " + totalErrors + " console/network errors found across " + pagesWithErrors + " pages");
            }

            // Save all reports
            saveExcelReport(workbook, excelFilePath);
            saveCsvReport(errorRecords, csvFilePath);
            consoleExtent.flush();

            System.out.println("\n✅ Detailed console/network error audit completed!");
            System.out.println("📊 FAIL-ONLY Excel report: " + excelFilePath);
            System.out.println("📊 Detailed CSV report: " + csvFilePath);
            System.out.println("📊 Enhanced ExtentReport: " + reportPath);

        } catch (Exception e) {
            System.err.println("❌ Error during detailed console error audit: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static List<DetailedError> analyzeConsoleErrors(WebDriver driver, String pageUrl) {
        List<DetailedError> errors = new ArrayList<>();
        LogEntries logEntries = driver.manage().logs().get(LogType.BROWSER);

        for (LogEntry entry : logEntries) {
            if (entry.getLevel() == Level.SEVERE || entry.getLevel() == Level.WARNING) {
                String message = entry.getMessage();
                DetailedError detailedError = categorizeConsoleError(message, entry.getLevel());
                detailedError.setTimestamp(new Date(entry.getTimestamp()));
                errors.add(detailedError);
            }
        }

        return errors;
    }

    private static List<DetailedError> analyzeNetworkErrors(WebDriver driver, String pageUrl) {
        List<DetailedError> errors = new ArrayList<>();
        LogEntries logs = driver.manage().logs().get(LogType.PERFORMANCE);

        for (LogEntry entry : logs) {
            try {
                JSONObject logJson = new JSONObject(entry.getMessage());
                JSONObject message = logJson.getJSONObject("message");

                if (message.has("method") && message.getString("method").equals("Network.responseReceived")) {
                    JSONObject response = message.getJSONObject("params").getJSONObject("response");
                    int status = response.getInt("status");
                    String requestUrl = response.getString("url");

                    if (status >= 400) {
                        DetailedError networkError = categorizeNetworkError(status, requestUrl);
                        networkError.setTimestamp(new Date(entry.getTimestamp()));
                        errors.add(networkError);
                    }
                }
            } catch (Exception ignored) {
                // Skip malformed entries
            }
        }

        return errors;
    }

    private static DetailedError categorizeConsoleError(String message, Level level) {
        DetailedError error = new DetailedError();
        error.setMessage(message);
        error.setSeverity(level == Level.SEVERE ? "CRITICAL" : "HIGH");

        String lowerMessage = message.toLowerCase();

        // Enhanced categorization
        if (lowerMessage.contains("content security policy") || lowerMessage.contains("csp")) {
            error.setCategory("SECURITY_ERROR");
            error.setSubcategory("CSP_VIOLATION");
            error.setRecommendation("Review and update Content Security Policy directives");
        } else if (lowerMessage.contains("uncaught typeerror") || lowerMessage.contains("uncaught referenceerror")) {
            error.setCategory("JAVASCRIPT_ERROR");
            error.setSubcategory("RUNTIME_ERROR");
            error.setRecommendation("Fix JavaScript runtime errors and undefined variables");
        } else if (lowerMessage.contains("syntaxerror")) {
            error.setCategory("JAVASCRIPT_ERROR");
            error.setSubcategory("SYNTAX_ERROR");
            error.setRecommendation("Fix JavaScript syntax errors");
        } else if (lowerMessage.contains("failed to load resource") || lowerMessage.contains("net::err")) {
            error.setCategory("NETWORK_ERROR");
            error.setSubcategory("RESOURCE_LOAD_FAILURE");
            error.setRecommendation("Verify resource URLs and server availability");
        } else if (lowerMessage.contains("mixed content")) {
            error.setCategory("SECURITY_ERROR");
            error.setSubcategory("MIXED_CONTENT");
            error.setRecommendation("Ensure all resources are loaded over HTTPS");
        } else if (lowerMessage.contains("cors")) {
            error.setCategory("NETWORK_ERROR");
            error.setSubcategory("CORS_ERROR");
            error.setRecommendation("Configure proper CORS headers for cross-origin requests");
        } else {
            error.setCategory("GENERAL_ERROR");
            error.setSubcategory("UNKNOWN_ERROR");
            error.setRecommendation("Investigate and categorize this error type");
        }

        // Extract source file and line number if available
        extractSourceInfo(message, error);

        return error;
    }

    private static DetailedError categorizeNetworkError(int status, String url) {
        DetailedError error = new DetailedError();
        error.setMessage("HTTP " + status + " error for: " + url);
        error.setCategory("NETWORK_ERROR");
        error.setSourceFile(url);

        if (status == 404) {
            error.setSubcategory("RESOURCE_NOT_FOUND");
            error.setSeverity("HIGH");
            error.setRecommendation("Verify resource URL and ensure file exists on server");
        } else if (status >= 500) {
            error.setSubcategory("SERVER_ERROR");
            error.setSeverity("CRITICAL");
            error.setRecommendation("Check server configuration and error logs");
        } else if (status == 403) {
            error.setSubcategory("ACCESS_FORBIDDEN");
            error.setSeverity("HIGH");
            error.setRecommendation("Check file permissions and authentication requirements");
        } else {
            error.setSubcategory("HTTP_ERROR_" + status);
            error.setSeverity("MEDIUM");
            error.setRecommendation("Review HTTP status code and server response");
        }

        return error;
    }

    private static void extractSourceInfo(String message, DetailedError error) {
        // Try to extract file and line number from error message
        try {
            if (message.contains(" at ") && message.contains(":")) {
                String[] parts = message.split(" at ");
                if (parts.length > 1) {
                    String location = parts[parts.length - 1].trim();
                    if (location.contains(":")) {
                        String[] fileParts = location.split(":");
                        if (fileParts.length >= 2) {
                            error.setSourceFile(fileParts[0]);
                            try {
                                error.setLineNumber(Integer.parseInt(fileParts[1]));
                            } catch (NumberFormatException e) {
                                // Line number not parseable
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            // Could not extract source info
        }
    }

    // Helper methods for Excel report generation
    private static void createDetailedErrorHeaders(Sheet sheet, Workbook workbook) {
        Row headerRow = sheet.createRow(0);
        String[] headers = {"Timestamp", "Page URL", "Category", "Subcategory", "Severity", 
            "Error Message", "Source File", "Line", "Recommendation"};

        CellStyle headerStyle = workbook.createCellStyle();
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerFont.setColor(IndexedColors.WHITE.getIndex());
        headerStyle.setFont(headerFont);
        headerStyle.setFillForegroundColor(IndexedColors.DARK_RED.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
    }

    private static void createCategoryHeaders(Sheet sheet, Workbook workbook) {
        Row headerRow = sheet.createRow(0);
        String[] headers = {"Error Category", "Count", "Percentage", "Severity", "Top Recommendation"};

        CellStyle headerStyle = workbook.createCellStyle();
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerStyle.setFont(headerFont);
        headerStyle.setFillForegroundColor(IndexedColors.LIGHT_BLUE.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
    }

    private static void createSummaryHeaders(Sheet sheet, Workbook workbook) {
        Row headerRow = sheet.createRow(0);
        String[] headers = {"Metric", "Value", "Percentage", "Status"};

        CellStyle headerStyle = workbook.createCellStyle();
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerStyle.setFont(headerFont);
        headerStyle.setFillForegroundColor(IndexedColors.LIGHT_GREEN.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
    }

    private static void writeDetailedErrorsToExcel(Sheet sheet, Map<String, List<DetailedError>> errorsByPage, Workbook workbook) {
        int rowNum = 1;
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

        for (Map.Entry<String, List<DetailedError>> entry : errorsByPage.entrySet()) {
            String pageUrl = entry.getKey();
            List<DetailedError> errors = entry.getValue();

            for (DetailedError error : errors) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(sdf.format(error.getTimestamp()));
                row.createCell(1).setCellValue(pageUrl);
                row.createCell(2).setCellValue(error.getCategory());
                row.createCell(3).setCellValue(error.getSubcategory());
                row.createCell(4).setCellValue(error.getSeverity());
                row.createCell(5).setCellValue(SitemapUtils.truncateText(error.getMessage(), 200));
                row.createCell(6).setCellValue(error.getSourceFile() != null ? error.getSourceFile() : "Unknown");
                row.createCell(7).setCellValue(error.getLineNumber());
                row.createCell(8).setCellValue(error.getRecommendation());

                // Color code by severity
                CellStyle cellStyle = workbook.createCellStyle();
                if ("CRITICAL".equals(error.getSeverity())) {
                    cellStyle.setFillForegroundColor(IndexedColors.RED.getIndex());
                } else if ("HIGH".equals(error.getSeverity())) {
                    cellStyle.setFillForegroundColor(IndexedColors.ORANGE.getIndex());
                } else {
                    cellStyle.setFillForegroundColor(IndexedColors.YELLOW.getIndex());
                }
                cellStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

                for (int i = 0; i < 9; i++) {
                    if (row.getCell(i) != null) {
                        row.getCell(i).setCellStyle(cellStyle);
                    }
                }
            }
        }

        // Auto-size columns
        for (int i = 0; i < 9; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    private static void writeCategoryAnalysis(Sheet sheet, Map<String, Integer> categories, Workbook workbook) {
        int rowNum = 1;
        int totalErrors = categories.values().stream().mapToInt(Integer::intValue).sum();

        List<Map.Entry<String, Integer>> sortedCategories = new ArrayList<>(categories.entrySet());
        sortedCategories.sort(Map.Entry.<String, Integer>comparingByValue().reversed());

        for (Map.Entry<String, Integer> entry : sortedCategories) {
            Row row = sheet.createRow(rowNum++);
            row.createCell(0).setCellValue(entry.getKey());
            row.createCell(1).setCellValue(entry.getValue());
            row.createCell(2).setCellValue(Math.round((entry.getValue() * 100.0) / totalErrors) + "%");

            String severity = entry.getKey().contains("CRITICAL") || entry.getKey().contains("SECURITY") ? "HIGH" : "MEDIUM";
            row.createCell(3).setCellValue(severity);
            row.createCell(4).setCellValue(getRecommendationForCategory(entry.getKey()));
        }

        // Auto-size columns
        for (int i = 0; i < 5; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    private static void writeSummaryAnalysis(Sheet sheet, int totalPages, int pagesWithErrors, 
                                           int totalErrors, int criticalErrors, Workbook workbook) {
        int rowNum = 1;

        // Summary metrics
        String[][] metrics = {
            {"Total Pages Analyzed", String.valueOf(totalPages), "100%", "INFO"},
            {"Pages with Errors", String.valueOf(pagesWithErrors), 
             Math.round((pagesWithErrors * 100.0) / totalPages) + "%", pagesWithErrors > 0 ? "WARNING" : "PASS"},
            {"Clean Pages", String.valueOf(totalPages - pagesWithErrors), 
             Math.round(((totalPages - pagesWithErrors) * 100.0) / totalPages) + "%", "PASS"},
            {"Total Errors Found", String.valueOf(totalErrors), "-", totalErrors > 0 ? "WARNING" : "PASS"},
            {"Critical Errors", String.valueOf(criticalErrors), 
             totalErrors > 0 ? Math.round((criticalErrors * 100.0) / totalErrors) + "%" : "0%", 
             criticalErrors > 0 ? "CRITICAL" : "PASS"}
        };

        for (String[] metric : metrics) {
            Row row = sheet.createRow(rowNum++);
            for (int i = 0; i < metric.length; i++) {
                row.createCell(i).setCellValue(metric[i]);
            }
        }

        // Auto-size columns
        for (int i = 0; i < 4; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    private static String getRecommendationForCategory(String category) {
        switch (category) {
            case "JAVASCRIPT_ERROR":
                return "Debug and fix JavaScript runtime errors";
            case "NETWORK_ERROR":
                return "Check resource URLs and server configuration";
            case "SECURITY_ERROR":
                return "Review security policies and HTTPS implementation";
            default:
                return "Investigate and resolve error category";
        }
    }

    public static void saveExcelReport(Workbook workbook, String filePath) {
        try (FileOutputStream fileOut = new FileOutputStream(filePath)) {
            workbook.write(fileOut);
            workbook.close();
        } catch (Exception e) {
            System.out.println("❌ Error saving Excel file: " + e.getMessage());
        }
    }

    public static void saveCsvReport(List<String[]> records, String filePath) {
        try (BufferedWriter writer = Files.newBufferedWriter(Paths.get(filePath))) {
            for (String[] record : records) {
                writer.write(String.join(",", record));
                writer.newLine();
            }
        } catch (Exception e) {
            System.out.println("❌ Error saving CSV file: " + e.getMessage());
        }
    }

    // Inner class for detailed error information
    private static class DetailedError {
        private String category;
        private String subcategory;
        private String severity;
        private String message;
        private String sourceFile;
        private int lineNumber;
        private String stackTrace;
        private String recommendation;
        private Date timestamp;
        private int count = 1;

        // Getters and setters
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }

        public String getSubcategory() { return subcategory; }
        public void setSubcategory(String subcategory) { this.subcategory = subcategory; }

        public String getSeverity() { return severity; }
        public void setSeverity(String severity) { this.severity = severity; }

        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }

        public String getSourceFile() { return sourceFile; }
        public void setSourceFile(String sourceFile) { this.sourceFile = sourceFile; }

        public int getLineNumber() { return lineNumber; }
        public void setLineNumber(int lineNumber) { this.lineNumber = lineNumber; }

        public String getStackTrace() { return stackTrace; }
        public void setStackTrace(String stackTrace) { this.stackTrace = stackTrace; }

        public String getRecommendation() { return recommendation; }
        public void setRecommendation(String recommendation) { this.recommendation = recommendation; }

        public Date getTimestamp() { return timestamp; }
        public void setTimestamp(Date timestamp) { this.timestamp = timestamp; }

        public int getCount() { return count; }
        public void setCount(int count) { this.count = count; }
    }
}