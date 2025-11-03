package com.automation;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.aventstack.extentreports.reporter.configuration.Theme;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.logging.LogEntries;
import org.openqa.selenium.logging.LogEntry;
import org.openqa.selenium.logging.LogType;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.*;
import java.util.logging.Level;
import java.text.SimpleDateFormat;

public class ViolationOnlyCSPChecker {

    public static void runAudit(List<String> testUrls) {
        try {
            // Ensure directories exist
            SitemapUtils.ensureOutputsDirectory();
            SitemapUtils.ensureReportsDirectory();

            System.setProperty("Webdriver.chrome.driver", System.getProperty("user.dir") + "/chromedriver");

            ChromeOptions options = new ChromeOptions();
            options.addArguments("--headless=new");
            options.addArguments("--no-sandbox");
            options.addArguments("--disable-dev-shm-usage");

            org.openqa.selenium.logging.LoggingPreferences logPrefs =
                    new org.openqa.selenium.logging.LoggingPreferences();
            logPrefs.enable(LogType.BROWSER, Level.ALL);
            options.setCapability("goog:loggingPrefs", logPrefs);

            WebDriver driver = new ChromeDriver(options);
            driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(10));

            String timestamp = ReportManager.getInstance().getTimestamp();
            String reportPath = "reports/CSP_Violations_ExtentReport_" + timestamp + ".html";

            // Initialize individual CSP ExtentReport
            ExtentSparkReporter sparkReporter = new ExtentSparkReporter(reportPath);
            sparkReporter.config().setTheme(Theme.STANDARD);
            sparkReporter.config().setDocumentTitle("CSP Violations Report - VIOLATIONS ONLY");
            sparkReporter.config().setReportName("Content Security Policy Violations Analysis");

            ExtentReports cspExtent = new ExtentReports();
            cspExtent.attachReporter(sparkReporter);
            cspExtent.setSystemInfo("Audit Type", "CSP Violations Analysis (Violations-Only)");
            cspExtent.setSystemInfo("Total URLs", String.valueOf(testUrls.size()));

            // Initialize workbook with multiple sheets - FIXED THE TYPO HERE
            Workbook workbook = new XSSFWorkbook();
            Sheet violationsSheet = workbook.createSheet("CSP_Violations");
            Sheet categoriesSheet = workbook.createSheet("Violation_Categories");
            Sheet summarySheet = workbook.createSheet("Security_Summary");

            // Create headers for violations sheet
            Row headerRow = violationsSheet.createRow(0);
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_RED.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            String[] headers = {"Timestamp", "Page URL", "Violation Type", "Violation Subtype", "Severity",
                    "Blocked Resource", "Directive", "Source Location", "Policy", "Recommendation", "Risk Level"};

            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            System.out.println("🛡️ Starting CSP violation audit for " + testUrls.size() + " URL(s) - VIOLATIONS-ONLY REPORTING");

            if (testUrls.isEmpty()) {
                System.out.println("❌ No URLs found for CSP audit");
                driver.quit();
                workbook.close();
                return;
            }

            // Create master report entry
            ExtentTest masterCSPTest = ReportManager.getInstance().createTest(
                    "🛡️ CSP Violation Audit", "Security policy violation analysis with violations-only reporting of " + testUrls.size() + " URL(s)");

            int processedCount = 0;
            int totalViolations = 0;
            int criticalViolations = 0;
            int pagesWithViolations = 0;
            Map<String, Integer> violationTypes = new HashMap<>();
            Map<String, List<CSPViolation>> violationsByPage = new HashMap<>();
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

            for (String pageUrl : testUrls) {
                processedCount++;
                System.out.println("🛡️ CSP Analysis (" + processedCount + "/" + testUrls.size() + "): " + pageUrl);

                List<CSPViolation> pageViolations = new ArrayList<>();

                try {
                    driver.get(pageUrl);
                    Thread.sleep(4000); // Allow time for CSP violations to be logged

                    LogEntries logs = driver.manage().logs().get(LogType.BROWSER);
                    for (LogEntry entry : logs) {
                        String message = entry.getMessage().toLowerCase();
                        if (isCSPViolation(message)) {
                            CSPViolation violation = analyzeCSPViolation(entry, pageUrl);
                            if (violation != null) {
                                pageViolations.add(violation);
                                violationTypes.put(violation.getType(),
                                        violationTypes.getOrDefault(violation.getType(), 0) + 1);
                            }
                        }
                    }

                    // VIOLATIONS-ONLY REPORTING: Only process pages with CSP violations
                    if (!pageViolations.isEmpty()) {
                        pagesWithViolations++;
                        violationsByPage.put(pageUrl, pageViolations);

                        ExtentTest pageTest = cspExtent.createTest("CSP Violations: " + SitemapUtils.truncateText(pageUrl, 50),
                                "Security policy violations found on: " + pageUrl);

                        pageTest.fail("❌ Found " + pageViolations.size() + " CSP violations on this page");

                        for (CSPViolation violation : pageViolations) {
                            totalViolations++;

                            if (violation.getSeverity().equals("CRITICAL")) {
                                criticalViolations++;
                                pageTest.fail("❌ CRITICAL: " + violation.getSubtype() + " - " +
                                        SitemapUtils.truncateText(violation.getBlockedResource(), 80));
                            } else if (violation.getSeverity().equals("HIGH")) {
                                pageTest.warning("⚠️ HIGH: " + violation.getSubtype() + " - " +
                                        SitemapUtils.truncateText(violation.getBlockedResource(), 80));
                            } else {
                                pageTest.info("ℹ️ " + violation.getSeverity() + ": " + violation.getSubtype() + " - " +
                                        SitemapUtils.truncateText(violation.getBlockedResource(), 80));
                            }

                            pageTest.info("🚫 Directive: " + violation.getDirective());
                            pageTest.info("📍 Source: " + (violation.getSourceLocation() != null ? violation.getSourceLocation() : "Unknown"));
                            pageTest.info("💡 Recommendation: " + violation.getRecommendation());
                            pageTest.info("⚠️ Risk Level: " + violation.getRiskLevel());
                        }
                    }

                } catch (Exception e) {
                    System.out.println("❌ Error accessing: " + pageUrl + " - " + e.getMessage());
                    // Log access errors
                    ExtentTest pageTest = cspExtent.createTest("ACCESS ERROR: " + SitemapUtils.truncateText(pageUrl, 50),
                            "Failed to analyze CSP on: " + pageUrl);
                    pageTest.fail("❌ CRITICAL ACCESS ERROR: " + e.getMessage());

                    totalViolations++;
                    criticalViolations++;
                    pagesWithViolations++;
                }
            }

            driver.quit();

            // Write detailed violation data to Excel
            writeViolationsToExcel(violationsSheet, violationsByPage, sdf, workbook);
            writeCategoryAnalysis(categoriesSheet, violationTypes, workbook);
            writeSecuritySummary(summarySheet, processedCount, pagesWithViolations, totalViolations,
                    criticalViolations, workbook);

            // Update master report with comprehensive security analysis
            masterCSPTest.info("**CSP Violation Audit Summary (VIOLATIONS-ONLY):**");
            masterCSPTest.info("• Total pages checked: " + processedCount);
            masterCSPTest.info("• Pages with CSP violations: " + pagesWithViolations + " (" +
                    Math.round((pagesWithViolations * 100.0) / processedCount) + "%)");
            masterCSPTest.info("• Total violations found: " + totalViolations);
            masterCSPTest.info("• Critical security violations: " + criticalViolations);
            masterCSPTest.info("• Violation types identified: " + violationTypes.size());
            masterCSPTest.info("• Secure pages (no violations): " + (processedCount - pagesWithViolations));

            if (!violationTypes.isEmpty()) {
                masterCSPTest.info("**Top Violation Types:**");
                violationTypes.entrySet().stream()
                        .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                        .limit(5)
                        .forEach(entry -> masterCSPTest.info("• " + entry.getKey() + ": " + entry.getValue() + " violations"));
            }

            if (totalViolations == 0) {
                masterCSPTest.pass("🎉 No CSP violations found - excellent security posture!");
            } else if (criticalViolations > (totalViolations * 0.3)) {
                masterCSPTest.fail("❌ High number of critical CSP violations found (" + criticalViolations + ") - immediate security review required");
            } else {
                masterCSPTest.warning("⚠️ " + totalViolations + " CSP violations found across " + pagesWithViolations + " pages - security review recommended");
            }

            // Save file
            String fileName = "outputs/CSP_Violations_Only_Report_" + timestamp + ".xlsx";
            FileOutputStream out = new FileOutputStream(fileName);
            workbook.write(out);
            out.close();
            workbook.close();

            cspExtent.flush();

            System.out.println("\n✅ CSP violation audit completed!");
            System.out.println("📊 Total pages checked: " + testUrls.size());
            System.out.println("📊 Pages with violations: " + pagesWithViolations);
            System.out.println("📊 Total CSP violations: " + totalViolations);
            System.out.println("📊 VIOLATIONS-ONLY Excel report: " + fileName);
            System.out.println("📊 Enhanced ExtentReport: " + reportPath);

        } catch (Exception e) {
            System.err.println("❌ Error during CSP violation audit: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // Rest of the methods remain the same...
    // [Including all the private methods from the original file]

    private static boolean isCSPViolation(String message) {
        return message.contains("content security policy") ||
                message.contains("csp") ||
                message.contains("refused to") ||
                message.contains("violat") ||
                message.contains("blocked") && (
                        message.contains("script") ||
                                message.contains("style") ||
                                message.contains("frame") ||
                                message.contains("connect") ||
                                message.contains("font") ||
                                message.contains("image") ||
                                message.contains("media") ||
                                message.contains("object")
                );
    }

    private static CSPViolation analyzeCSPViolation(LogEntry entry, String pageUrl) {
        String message = entry.getMessage();
        CSPViolation violation = new CSPViolation();
        violation.setTimestamp(new Date(entry.getTimestamp()));
        violation.setPageUrl(pageUrl);
        violation.setOriginalMessage(message);

        String lowerMessage = message.toLowerCase();

        // Determine violation type and subtype
        if (lowerMessage.contains("script-src") || (lowerMessage.contains("script") && lowerMessage.contains("refused"))) {
            violation.setType("SCRIPT_VIOLATION");
            violation.setDirective("script-src");
            if (lowerMessage.contains("unsafe-inline")) {
                violation.setSubtype("INLINE_SCRIPT_BLOCKED");
                violation.setSeverity("HIGH");
                violation.setRecommendation("Use nonces or hashes for inline scripts, or move scripts to external files");
                violation.setRiskLevel("XSS_PREVENTION");
            } else if (lowerMessage.contains("unsafe-eval")) {
                violation.setSubtype("EVAL_BLOCKED");
                violation.setSeverity("CRITICAL");
                violation.setRecommendation("Remove eval() usage and replace with safer alternatives");
                violation.setRiskLevel("CODE_INJECTION_PREVENTION");
            } else {
                violation.setSubtype("EXTERNAL_SCRIPT_BLOCKED");
                violation.setSeverity("MEDIUM");
                violation.setRecommendation("Add script source to CSP script-src directive or verify if script is necessary");
                violation.setRiskLevel("RESOURCE_LOADING");
            }

        } else if (lowerMessage.contains("style-src") || (lowerMessage.contains("style") && lowerMessage.contains("refused"))) {
            violation.setType("STYLE_VIOLATION");
            violation.setDirective("style-src");
            if (lowerMessage.contains("unsafe-inline")) {
                violation.setSubtype("INLINE_STYLE_BLOCKED");
                violation.setSeverity("MEDIUM");
                violation.setRecommendation("Use nonces for inline styles or move styles to external CSS files");
                violation.setRiskLevel("STYLE_INJECTION_PREVENTION");
            } else {
                violation.setSubtype("EXTERNAL_STYLE_BLOCKED");
                violation.setSeverity("LOW");
                violation.setRecommendation("Add stylesheet source to CSP style-src directive");
                violation.setRiskLevel("RESOURCE_LOADING");
            }

        } else if (lowerMessage.contains("img-src") || (lowerMessage.contains("image") && lowerMessage.contains("refused"))) {
            violation.setType("IMAGE_VIOLATION");
            violation.setSubtype("EXTERNAL_IMAGE_BLOCKED");
            violation.setDirective("img-src");
            violation.setSeverity("LOW");
            violation.setRecommendation("Add image source to CSP img-src directive");
            violation.setRiskLevel("RESOURCE_LOADING");
        } else if (lowerMessage.contains("connect-src") || (lowerMessage.contains("connect") && lowerMessage.contains("refused"))) {
            violation.setType("CONNECTION_VIOLATION");
            violation.setSubtype("AJAX_REQUEST_BLOCKED");
            violation.setDirective("connect-src");
            violation.setSeverity("HIGH");
            violation.setRecommendation("Add API endpoint to CSP connect-src directive");
            violation.setRiskLevel("DATA_EXFILTRATION_PREVENTION");
        } else if (lowerMessage.contains("frame-src") || (lowerMessage.contains("frame") && lowerMessage.contains("refused"))) {
            violation.setType("FRAME_VIOLATION");
            violation.setSubtype("IFRAME_BLOCKED");
            violation.setDirective("frame-src");
            violation.setSeverity("MEDIUM");
            violation.setRecommendation("Add iframe source to CSP frame-src directive or verify if iframe is necessary");
            violation.setRiskLevel("CLICKJACKING_PREVENTION");
        } else if (lowerMessage.contains("font-src") || (lowerMessage.contains("font") && lowerMessage.contains("refused"))) {
            violation.setType("FONT_VIOLATION");
            violation.setSubtype("WEB_FONT_BLOCKED");
            violation.setDirective("font-src");
            violation.setSeverity("LOW");
            violation.setRecommendation("Add font source to CSP font-src directive");
            violation.setRiskLevel("RESOURCE_LOADING");
        } else {
            violation.setType("GENERAL_CSP_VIOLATION");
            violation.setSubtype("UNKNOWN_VIOLATION");
            violation.setDirective("unknown");
            violation.setSeverity("MEDIUM");
            violation.setRecommendation("Review CSP policy and blocked resource");
            violation.setRiskLevel("POLICY_ENFORCEMENT");
        }

        // Extract blocked resource if possible
        violation.setBlockedResource(extractBlockedResource(message));
        // Extract source location if available
        violation.setSourceLocation(extractSourceLocation(message));

        return violation;
    }

    private static String extractBlockedResource(String message) {
        // Try to extract the blocked resource URL from the CSP violation message
        try {
            if (message.contains("'") && message.contains("'")) {
                int start = message.indexOf("'") + 1;
                int end = message.indexOf("'", start);
                if (end > start) {
                    return message.substring(start, end);
                }
            }

            // Alternative extraction methods for different CSP violation formats
            if (message.contains("http")) {
                String[] parts = message.split("\\s+");
                for (String part : parts) {
                    if (part.startsWith("http")) {
                        return part.replaceAll("[\"']", "");
                    }
                }
            }
            return "Unknown resource";
        } catch (Exception e) {
            return "Could not extract resource";
        }
    }

    private static String extractSourceLocation(String message) {
        // Try to extract source file and line number
        try {
            if (message.contains(" at ") && message.contains(":")) {
                String[] parts = message.split(" at ");
                if (parts.length > 1) {
                    String location = parts[parts.length - 1].trim();
                    return location.split("\\s+")[0]; // Get first part before any spaces
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private static void writeViolationsToExcel(Sheet sheet, Map<String, List<CSPViolation>> violationsByPage,
                                               SimpleDateFormat sdf, Workbook workbook) {
        int rowNum = 1;
        for (Map.Entry<String, List<CSPViolation>> entry : violationsByPage.entrySet()) {
            String pageUrl = entry.getKey();
            List<CSPViolation> violations = entry.getValue();

            for (CSPViolation violation : violations) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(sdf.format(violation.getTimestamp()));
                row.createCell(1).setCellValue(pageUrl);
                row.createCell(2).setCellValue(violation.getType());
                row.createCell(3).setCellValue(violation.getSubtype());
                row.createCell(4).setCellValue(violation.getSeverity());
                row.createCell(5).setCellValue(SitemapUtils.truncateText(violation.getBlockedResource(), 100));
                row.createCell(6).setCellValue(violation.getDirective());
                row.createCell(7).setCellValue(violation.getSourceLocation() != null ? violation.getSourceLocation() : "Unknown");
                row.createCell(8).setCellValue("CSP Policy Active");
                row.createCell(9).setCellValue(violation.getRecommendation());
                row.createCell(10).setCellValue(violation.getRiskLevel());

                // Color code by severity
                CellStyle cellStyle = workbook.createCellStyle();
                if ("CRITICAL".equals(violation.getSeverity())) {
                    cellStyle.setFillForegroundColor(IndexedColors.RED.getIndex());
                } else if ("HIGH".equals(violation.getSeverity())) {
                    cellStyle.setFillForegroundColor(IndexedColors.ORANGE.getIndex());
                } else if ("MEDIUM".equals(violation.getSeverity())) {
                    cellStyle.setFillForegroundColor(IndexedColors.YELLOW.getIndex());
                } else {
                    cellStyle.setFillForegroundColor(IndexedColors.LIGHT_YELLOW.getIndex());
                }

                cellStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                for (int i = 0; i < 11; i++) {
                    if (row.getCell(i) != null) {
                        row.getCell(i).setCellStyle(cellStyle);
                    }
                }
            }
        }

        // Auto-size columns
        for (int i = 0; i < 11; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    private static void writeCategoryAnalysis(Sheet sheet, Map<String, Integer> categories, Workbook workbook) {
        // Create header
        Row headerRow = sheet.createRow(0);
        CellStyle headerStyle = workbook.createCellStyle();
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerStyle.setFont(headerFont);
        headerStyle.setFillForegroundColor(IndexedColors.LIGHT_BLUE.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

        String[] headers = {"Violation Type", "Count", "Percentage", "Risk Level", "Priority"};
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }

        int rowNum = 1;
        int totalViolations = categories.values().stream().mapToInt(Integer::intValue).sum();

        List<Map.Entry<String, Integer>> sortedCategories = new ArrayList<>(categories.entrySet());
        sortedCategories.sort(Map.Entry.<String, Integer>comparingByValue().reversed());

        for (Map.Entry<String, Integer> entry : sortedCategories) {
            Row row = sheet.createRow(rowNum++);
            row.createCell(0).setCellValue(entry.getKey());
            row.createCell(1).setCellValue(entry.getValue());
            row.createCell(2).setCellValue(Math.round((entry.getValue() * 100.0) / totalViolations) + "%");

            String riskLevel = getRiskLevelForViolationType(entry.getKey());
            String priority = riskLevel.equals("HIGH") || riskLevel.equals("CRITICAL") ? "IMMEDIATE" : "MEDIUM";
            row.createCell(3).setCellValue(riskLevel);
            row.createCell(4).setCellValue(priority);
        }

        // Auto-size columns
        for (int i = 0; i < 5; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    private static void writeSecuritySummary(Sheet sheet, int totalPages, int pagesWithViolations,
                                             int totalViolations, int criticalViolations, Workbook workbook) {
        // Create header
        Row headerRow = sheet.createRow(0);
        CellStyle headerStyle = workbook.createCellStyle();
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerStyle.setFont(headerFont);
        headerStyle.setFillForegroundColor(IndexedColors.LIGHT_GREEN.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

        String[] headers = {"Security Metric", "Value", "Percentage", "Security Status"};
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }

        int rowNum = 1;
        String[][] securityMetrics = {
                {"Total Pages Analyzed", String.valueOf(totalPages), "100%", "INFO"},
                {"Pages with CSP Violations", String.valueOf(pagesWithViolations),
                        Math.round((pagesWithViolations * 100.0) / totalPages) + "%",
                        pagesWithViolations > 0 ? "VULNERABLE" : "SECURE"},
                {"Secure Pages", String.valueOf(totalPages - pagesWithViolations),
                        Math.round(((totalPages - pagesWithViolations) * 100.0) / totalPages) + "%", "SECURE"},
                {"Total Security Violations", String.valueOf(totalViolations), "-",
                        totalViolations > 0 ? "VULNERABLE" : "SECURE"},
                {"Critical Violations", String.valueOf(criticalViolations),
                        totalViolations > 0 ? Math.round((criticalViolations * 100.0) / totalViolations) + "%" : "0%",
                        criticalViolations > 0 ? "HIGH_RISK" : "SECURE"},
                {"Security Score", String.valueOf(Math.max(0, 100 - (pagesWithViolations * 100 / totalPages))), "%",
                        pagesWithViolations == 0 ? "EXCELLENT" : pagesWithViolations < totalPages * 0.1 ? "GOOD" : "NEEDS_IMPROVEMENT"}
        };

        for (String[] metric : securityMetrics) {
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

    private static String getRiskLevelForViolationType(String violationType) {
        switch (violationType) {
            case "SCRIPT_VIOLATION":
                return "CRITICAL";
            case "CONNECTION_VIOLATION":
                return "HIGH";
            case "FRAME_VIOLATION":
                return "MEDIUM";
            case "STYLE_VIOLATION":
                return "MEDIUM";
            default:
                return "LOW";
        }
    }

    // Inner class for CSP violation details
    private static class CSPViolation {
        private Date timestamp;
        private String pageUrl;
        private String type;
        private String subtype;
        private String severity;
        private String blockedResource;
        private String directive;
        private String sourceLocation;
        private String recommendation;
        private String riskLevel;
        private String originalMessage;

        // Getters and setters
        public Date getTimestamp() { return timestamp; }
        public void setTimestamp(Date timestamp) { this.timestamp = timestamp; }

        public String getPageUrl() { return pageUrl; }
        public void setPageUrl(String pageUrl) { this.pageUrl = pageUrl; }

        public String getType() { return type; }
        public void setType(String type) { this.type = type; }

        public String getSubtype() { return subtype; }
        public void setSubtype(String subtype) { this.subtype = subtype; }

        public String getSeverity() { return severity; }
        public void setSeverity(String severity) { this.severity = severity; }

        public String getBlockedResource() { return blockedResource; }
        public void setBlockedResource(String blockedResource) { this.blockedResource = blockedResource; }

        public String getDirective() { return directive; }
        public void setDirective(String directive) { this.directive = directive; }

        public String getSourceLocation() { return sourceLocation; }
        public void setSourceLocation(String sourceLocation) { this.sourceLocation = sourceLocation; }

        public String getRecommendation() { return recommendation; }
        public void setRecommendation(String recommendation) { this.recommendation = recommendation; }

        public String getRiskLevel() { return riskLevel; }
        public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }

        public String getOriginalMessage() { return originalMessage; }
        public void setOriginalMessage(String originalMessage) { this.originalMessage = originalMessage; }
    }
}