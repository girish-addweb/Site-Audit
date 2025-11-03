package com.automation;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.aventstack.extentreports.reporter.configuration.Theme;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.*;
import java.time.Duration;
import java.util.*;

public class IssueOnlyFontsAudit {

    public static void runAudit(List<String> testUrls) {
        try {
            // Ensure directories exist
            SitemapUtils.ensureOutputsDirectory();
            SitemapUtils.ensureReportsDirectory();

            System.setProperty("Webdriver.chrome.driver", System.getProperty("user.dir") + "/chromedriver");

            ChromeOptions options = new ChromeOptions();
            options.addArguments("--headless");
            options.addArguments("--no-sandbox");
            options.addArguments("--disable-dev-shm-usage");

            WebDriver driver = new ChromeDriver(options);
            driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(10));

            String timestamp = ReportManager.getInstance().getTimestamp();
            String reportPath = "reports/Font_Issues_ExtentReport_" + timestamp + ".html";

            // Initialize individual Font Audit ExtentReport
            ExtentSparkReporter sparkReporter = new ExtentSparkReporter(reportPath);
            sparkReporter.config().setTheme(Theme.STANDARD);
            sparkReporter.config().setDocumentTitle("Font Issues Report - FAIL ONLY");
            sparkReporter.config().setReportName("Typography Issues & Consistency Analysis");

            ExtentReports fontExtent = new ExtentReports();
            fontExtent.attachReporter(sparkReporter);
            fontExtent.setSystemInfo("Audit Type", "Font & Typography Issues Analysis (Fail-Only)");
            fontExtent.setSystemInfo("Total URLs", String.valueOf(testUrls.size()));

            // Prepare Excel workbook and sheet for issues only
            XSSFWorkbook workbook = new XSSFWorkbook();
            Sheet issuesSheet = workbook.createSheet("Font Issues");
            Sheet summarySheet = workbook.createSheet("Typography Summary");

            String[] headers = {"Page URL", "Issue Type", "Issue Description", "Severity", "Element Info", 
                "Font Family", "Font Size", "Font Weight", "Recommendation", "Impact Level"};
            Row headerRow = issuesSheet.createRow(0);

            // Create header style
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_GREEN.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            System.out.println("🎨 Starting font & typography audit for " + testUrls.size() + " URL(s) - ISSUE-ONLY REPORTING");

            if (testUrls.isEmpty()) {
                System.out.println("❌ No URLs found for font audit");
                driver.quit();
                workbook.close();
                return;
            }

            // Create master report entry
            ExtentTest masterFontTest = ReportManager.getInstance().createTest(
                "🎨 Font & Typography Audit", "Issue-focused typography analysis of " + testUrls.size() + " URL(s)");

            // Tags to check - comprehensive list
            String[] tagsToCheck = {
                    "h1", "h2", "h3", "h4", "h5", "h6",
                    "p", "span", "a", "li", "td", "th",
                    "button", "label", "div", "article", "section"
            };

            Map<String, Integer> globalFontUsage = new HashMap<>();
            Map<String, List<FontIssue>> issuesByPage = new HashMap<>();
            Set<String> commonSystemFonts = getCommonSystemFonts();

            int processedCount = 0;
            int pagesWithIssues = 0;
            int totalIssues = 0;
            int criticalIssues = 0;
            int excelRow = 1;

            for (String url : testUrls) {
                processedCount++;
                System.out.println("🎨 Font Analysis (" + processedCount + "/" + testUrls.size() + "): " + url);

                List<FontIssue> pageIssues = new ArrayList<>();
                Map<String, Integer> pageFontUsage = new HashMap<>();

                try {
                    driver.get(url);
                    Thread.sleep(3000);

                    // Analyze fonts and identify issues
                    for (String tag : tagsToCheck) {
                        List<WebElement> elements = driver.findElements(By.tagName(tag));
                        for (WebElement elem : elements) {
                            try {
                                FontAnalysis analysis = analyzeFontElement(elem, tag);
                                if (analysis != null) {
                                    // Count font usage
                                    String primaryFont = analysis.getPrimaryFont();
                                    pageFontUsage.put(primaryFont, pageFontUsage.getOrDefault(primaryFont, 0) + 1);
                                    globalFontUsage.put(primaryFont, globalFontUsage.getOrDefault(primaryFont, 0) + 1);

                                    // Check for font issues
                                    List<FontIssue> elementIssues = identifyFontIssues(analysis, elem, url);
                                    pageIssues.addAll(elementIssues);
                                }
                            } catch (Exception e) {
                                // Skip problematic elements
                                continue;
                            }
                        }
                    }

                    // Check for page-level typography issues
                    List<FontIssue> pageWideIssues = checkPageWideTypographyIssues(pageFontUsage, url, 
                        commonSystemFonts);
                    pageIssues.addAll(pageWideIssues);

                    // ISSUE-ONLY REPORTING: Only process pages with font issues
                    if (!pageIssues.isEmpty()) {
                        pagesWithIssues++;
                        issuesByPage.put(url, pageIssues);

                        ExtentTest pageTest = fontExtent.createTest("Font Issues: " + SitemapUtils.truncateText(url, 50), 
                            "Typography issues found on: " + url);

                        pageTest.warning("⚠️ Found " + pageIssues.size() + " typography issues on this page");

                        for (FontIssue issue : pageIssues) {
                            totalIssues++;

                            if (issue.getSeverity().equals("CRITICAL")) {
                                criticalIssues++;
                                pageTest.fail("❌ CRITICAL: " + issue.getDescription());
                            } else if (issue.getSeverity().equals("HIGH")) {
                                pageTest.warning("⚠️ HIGH: " + issue.getDescription());
                            } else {
                                pageTest.info("ℹ️ " + issue.getSeverity() + ": " + issue.getDescription());
                            }

                            pageTest.info("💡 Recommendation: " + issue.getRecommendation());

                            // Write issue to Excel
                            Row row = issuesSheet.createRow(excelRow++);
                            row.createCell(0).setCellValue(url);
                            row.createCell(1).setCellValue(issue.getType());
                            row.createCell(2).setCellValue(issue.getDescription());
                            row.createCell(3).setCellValue(issue.getSeverity());
                            row.createCell(4).setCellValue(issue.getElementInfo());
                            row.createCell(5).setCellValue(issue.getFontFamily());
                            row.createCell(6).setCellValue(issue.getFontSize());
                            row.createCell(7).setCellValue(issue.getFontWeight());
                            row.createCell(8).setCellValue(issue.getRecommendation());
                            row.createCell(9).setCellValue(issue.getImpactLevel());

                            // Color code by severity
                            CellStyle cellStyle = workbook.createCellStyle();
                            if ("CRITICAL".equals(issue.getSeverity())) {
                                cellStyle.setFillForegroundColor(IndexedColors.RED.getIndex());
                            } else if ("HIGH".equals(issue.getSeverity())) {
                                cellStyle.setFillForegroundColor(IndexedColors.ORANGE.getIndex());
                            } else {
                                cellStyle.setFillForegroundColor(IndexedColors.YELLOW.getIndex());
                            }
                            cellStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

                            for (int i = 0; i < headers.length; i++) {
                                if (row.getCell(i) != null) {
                                    row.getCell(i).setCellStyle(cellStyle);
                                }
                            }
                        }
                    }

                } catch (Exception e) {
                    System.out.println("❌ Error processing " + url + ": " + e.getMessage());

                    // Log access errors as critical issues
                    ExtentTest pageTest = fontExtent.createTest("ERROR: " + SitemapUtils.truncateText(url, 50), 
                        "Failed to analyze fonts on: " + url);
                    pageTest.fail("❌ CRITICAL ERROR: " + e.getMessage());

                    Row row = issuesSheet.createRow(excelRow++);
                    row.createCell(0).setCellValue(url);
                    row.createCell(1).setCellValue("ACCESS_ERROR");
                    row.createCell(2).setCellValue("Failed to analyze page fonts: " + e.getMessage());
                    row.createCell(3).setCellValue("CRITICAL");
                    row.createCell(8).setCellValue("Check page accessibility and loading issues");

                    totalIssues++;
                    criticalIssues++;
                    pagesWithIssues++;
                }
            }

            driver.quit();

            // Create typography summary
            createTypographySummary(summarySheet, processedCount, pagesWithIssues, totalIssues, 
                criticalIssues, globalFontUsage, workbook);

            // Update master report with issue-focused summary
            masterFontTest.info("**Font & Typography Audit Summary (ISSUE-ONLY):**");
            masterFontTest.info("• Total URLs processed: " + processedCount);
            masterFontTest.info("• Pages with typography issues: " + pagesWithIssues + " (" + 
                Math.round((pagesWithIssues * 100.0) / processedCount) + "%)");
            masterFontTest.info("• Total font issues found: " + totalIssues);
            masterFontTest.info("• Critical typography issues: " + criticalIssues);
            masterFontTest.info("• Unique font families detected: " + globalFontUsage.size());
            masterFontTest.info("• Clean pages (no issues): " + (processedCount - pagesWithIssues));

            // Add font diversity analysis
            if (globalFontUsage.size() > 15) {
                masterFontTest.fail("❌ Excessive font diversity detected (" + globalFontUsage.size() + 
                    " families) - impacts performance and consistency");
            } else if (globalFontUsage.size() > 8) {
                masterFontTest.warning("⚠️ High font diversity (" + globalFontUsage.size() + 
                    " families) - consider consolidation");
            } else if (totalIssues > 0) {
                masterFontTest.warning("⚠️ Typography issues found - review for consistency and accessibility");
            } else {
                masterFontTest.pass("🎉 No significant typography issues found!");
            }

            // Auto-size columns
            for (int i = 0; i < headers.length; i++) {
                issuesSheet.autoSizeColumn(i);
            }

            String outputPath = "outputs/Font_Issues_Report_" + timestamp + ".xlsx";
            try (FileOutputStream out = new FileOutputStream(outputPath)) {
                workbook.write(out);
            }
            workbook.close();
            fontExtent.flush();

            System.out.println("\n✅ Font & typography audit completed!");
            System.out.println("📊 Pages with issues: " + pagesWithIssues + "/" + processedCount);
            System.out.println("📊 Total typography issues: " + totalIssues);
            System.out.println("📊 ISSUE-ONLY Excel report: " + outputPath);
            System.out.println("📊 Enhanced ExtentReport: " + reportPath);

        } catch (Exception e) {
            System.err.println("❌ Error during font audit: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static FontAnalysis analyzeFontElement(WebElement element, String tagName) {
        try {
            String text = element.getText().trim();
            if (text.isEmpty()) {
                return null;
            }

            String fontFamily = element.getCssValue("font-family");
            String fontSize = element.getCssValue("font-size");
            String fontWeight = element.getCssValue("font-weight");
            String lineHeight = element.getCssValue("line-height");
            String color = element.getCssValue("color");

            if (fontFamily != null) {
                fontFamily = fontFamily.toLowerCase()
                        .replaceAll("\"", "")
                        .replaceAll("\\s+", " ")
                        .trim();
            }

            return new FontAnalysis(tagName, text, fontFamily, fontSize, fontWeight, lineHeight, color, element);
        } catch (Exception e) {
            return null;
        }
    }

    private static List<FontIssue> identifyFontIssues(FontAnalysis analysis, WebElement element, String url) {
        List<FontIssue> issues = new ArrayList<>();

        // Check for font loading issues
        if (analysis.getFontFamily().contains("times new roman") && 
            !analysis.getTagName().equals("body")) {
            issues.add(new FontIssue(
                "FALLBACK_FONT", 
                "Element using fallback font (Times New Roman) - custom font may have failed to load",
                "HIGH",
                analysis.getTagName() + ": " + SitemapUtils.truncateText(analysis.getText(), 50),
                analysis.getFontFamily(),
                analysis.getFontSize(),
                analysis.getFontWeight(),
                "Check web font loading and provide proper fallbacks",
                "PERFORMANCE"
            ));
        }

        // Check for accessibility issues
        if (analysis.getFontSize() != null) {
            try {
                double fontSize = Double.parseDouble(analysis.getFontSize().replaceAll("[^0-9.]", ""));
                if (fontSize < 14 && (analysis.getTagName().equals("p") || analysis.getTagName().equals("li"))) {
                    issues.add(new FontIssue(
                        "FONT_TOO_SMALL",
                        "Font size too small for body text (" + fontSize + "px) - accessibility concern",
                        "HIGH",
                        analysis.getTagName() + ": " + SitemapUtils.truncateText(analysis.getText(), 50),
                        analysis.getFontFamily(),
                        analysis.getFontSize(),
                        analysis.getFontWeight(),
                        "Increase font size to at least 14px for better readability",
                        "ACCESSIBILITY"
                    ));
                }

                if (fontSize > 48 && analysis.getTagName().startsWith("h")) {
                    issues.add(new FontIssue(
                        "HEADING_TOO_LARGE",
                        "Heading font size excessively large (" + fontSize + "px) - may impact layout",
                        "MEDIUM",
                        analysis.getTagName() + ": " + SitemapUtils.truncateText(analysis.getText(), 50),
                        analysis.getFontFamily(),
                        analysis.getFontSize(),
                        analysis.getFontWeight(),
                        "Consider reducing heading size for better visual hierarchy",
                        "DESIGN"
                    ));
                }
            } catch (NumberFormatException e) {
                // Could not parse font size
            }
        }

        // Check for font weight issues
        if (analysis.getFontWeight() != null) {
            if ("100".equals(analysis.getFontWeight()) || "200".equals(analysis.getFontWeight())) {
                issues.add(new FontIssue(
                    "FONT_TOO_THIN",
                    "Font weight too thin (" + analysis.getFontWeight() + ") - may be hard to read",
                    "MEDIUM",
                    analysis.getTagName() + ": " + SitemapUtils.truncateText(analysis.getText(), 50),
                    analysis.getFontFamily(),
                    analysis.getFontSize(),
                    analysis.getFontWeight(),
                    "Use font weight of at least 300 for better readability",
                    "ACCESSIBILITY"
                ));
            }
        }

        // Check for custom font usage without fallbacks
        if (analysis.getFontFamily() != null && 
            !analysis.getFontFamily().contains("arial") && 
            !analysis.getFontFamily().contains("helvetica") &&
            !analysis.getFontFamily().contains("georgia") &&
            !analysis.getFontFamily().contains("times") &&
            !analysis.getFontFamily().contains("serif") &&
            !analysis.getFontFamily().contains("sans-serif") &&
            !analysis.getFontFamily().contains("monospace")) {

            issues.add(new FontIssue(
                "MISSING_FALLBACK",
                "Custom font without proper fallback fonts specified",
                "MEDIUM",
                analysis.getTagName() + ": " + SitemapUtils.truncateText(analysis.getText(), 50),
                analysis.getFontFamily(),
                analysis.getFontSize(),
                analysis.getFontWeight(),
                "Add system font fallbacks to font-family declaration",
                "PERFORMANCE"
            ));
        }

        return issues;
    }

    private static List<FontIssue> checkPageWideTypographyIssues(Map<String, Integer> pageFonts, String url, 
                                                                Set<String> systemFonts) {
        List<FontIssue> issues = new ArrayList<>();

        // Check for too many font families on one page
        if (pageFonts.size() > 8) {
            issues.add(new FontIssue(
                "TOO_MANY_FONTS",
                "Excessive font diversity on page (" + pageFonts.size() + " different families)",
                "HIGH",
                "Page-wide analysis",
                String.join(", ", pageFonts.keySet()),
                "Various",
                "Various",
                "Limit to 2-3 font families maximum for consistency",
                "DESIGN"
            ));
        }

        // Check for lack of web-safe fonts
        boolean hasWebSafeFont = pageFonts.keySet().stream()
            .anyMatch(font -> systemFonts.contains(font.toLowerCase()));

        if (!hasWebSafeFont && pageFonts.size() > 1) {
            issues.add(new FontIssue(
                "NO_WEB_SAFE_FALLBACK",
                "Page relies entirely on custom fonts without web-safe fallbacks",
                "MEDIUM",
                "Page-wide analysis",
                String.join(", ", pageFonts.keySet()),
                "Various",
                "Various",
                "Include web-safe fonts as fallbacks in font stacks",
                "PERFORMANCE"
            ));
        }

        return issues;
    }

    private static Set<String> getCommonSystemFonts() {
        return new HashSet<>(Arrays.asList(
            "arial", "helvetica", "georgia", "times", "times new roman",
            "courier", "courier new", "verdana", "trebuchet ms", "tahoma",
            "sans-serif", "serif", "monospace", "cursive", "fantasy"
        ));
    }

    private static void createTypographySummary(Sheet sheet, int totalPages, int pagesWithIssues, 
                                              int totalIssues, int criticalIssues, 
                                              Map<String, Integer> fontUsage, Workbook workbook) {
        // Create summary header
        Row headerRow = sheet.createRow(0);
        CellStyle headerStyle = workbook.createCellStyle();
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerStyle.setFont(headerFont);
        headerStyle.setFillForegroundColor(IndexedColors.LIGHT_BLUE.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

        String[] headers = {"Metric", "Value", "Percentage", "Status"};
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }

        // Add summary data
        int rowNum = 1;
        String[][] summaryData = {
            {"Total Pages Analyzed", String.valueOf(totalPages), "100%", "INFO"},
            {"Pages with Typography Issues", String.valueOf(pagesWithIssues), 
             Math.round((pagesWithIssues * 100.0) / totalPages) + "%", 
             pagesWithIssues > 0 ? "WARNING" : "PASS"},
            {"Clean Pages", String.valueOf(totalPages - pagesWithIssues), 
             Math.round(((totalPages - pagesWithIssues) * 100.0) / totalPages) + "%", "PASS"},
            {"Total Typography Issues", String.valueOf(totalIssues), "-", 
             totalIssues > 0 ? "WARNING" : "PASS"},
            {"Critical Issues", String.valueOf(criticalIssues), 
             totalIssues > 0 ? Math.round((criticalIssues * 100.0) / totalIssues) + "%" : "0%", 
             criticalIssues > 0 ? "CRITICAL" : "PASS"},
            {"Unique Font Families", String.valueOf(fontUsage.size()), "-", 
             fontUsage.size() > 10 ? "WARNING" : "PASS"}
        };

        for (String[] data : summaryData) {
            Row row = sheet.createRow(rowNum++);
            for (int i = 0; i < data.length; i++) {
                row.createCell(i).setCellValue(data[i]);
            }
        }

        // Add top fonts section
        if (!fontUsage.isEmpty()) {
            rowNum += 2;
            Row fontsHeaderRow = sheet.createRow(rowNum++);
            fontsHeaderRow.createCell(0).setCellValue("Top Font Families");
            fontsHeaderRow.createCell(1).setCellValue("Usage Count");
            fontsHeaderRow.createCell(2).setCellValue("Percentage");

            List<Map.Entry<String, Integer>> sortedFonts = new ArrayList<>(fontUsage.entrySet());
            sortedFonts.sort(Map.Entry.<String, Integer>comparingByValue().reversed());

            int totalUsage = fontUsage.values().stream().mapToInt(Integer::intValue).sum();

            for (int i = 0; i < Math.min(10, sortedFonts.size()); i++) {
                Map.Entry<String, Integer> entry = sortedFonts.get(i);
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(entry.getKey());
                row.createCell(1).setCellValue(entry.getValue());
                row.createCell(2).setCellValue(Math.round((entry.getValue() * 100.0) / totalUsage) + "%");
            }
        }

        // Auto-size columns
        for (int i = 0; i < 4; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    // Inner classes for font analysis
    private static class FontAnalysis {
        private String tagName;
        private String text;
        private String fontFamily;
        private String fontSize;
        private String fontWeight;
        private String lineHeight;
        private String color;
        private WebElement element;

        public FontAnalysis(String tagName, String text, String fontFamily, String fontSize, 
                          String fontWeight, String lineHeight, String color, WebElement element) {
            this.tagName = tagName;
            this.text = text;
            this.fontFamily = fontFamily;
            this.fontSize = fontSize;
            this.fontWeight = fontWeight;
            this.lineHeight = lineHeight;
            this.color = color;
            this.element = element;
        }

        public String getPrimaryFont() {
            if (fontFamily != null && fontFamily.contains(",")) {
                return fontFamily.split(",")[0].trim();
            }
            return fontFamily;
        }

        // Getters
        public String getTagName() { return tagName; }
        public String getText() { return text; }
        public String getFontFamily() { return fontFamily; }
        public String getFontSize() { return fontSize; }
        public String getFontWeight() { return fontWeight; }
        public String getLineHeight() { return lineHeight; }
        public String getColor() { return color; }
        public WebElement getElement() { return element; }
    }

    private static class FontIssue {
        private String type;
        private String description;
        private String severity;
        private String elementInfo;
        private String fontFamily;
        private String fontSize;
        private String fontWeight;
        private String recommendation;
        private String impactLevel;

        public FontIssue(String type, String description, String severity, String elementInfo,
                        String fontFamily, String fontSize, String fontWeight, String recommendation,
                        String impactLevel) {
            this.type = type;
            this.description = description;
            this.severity = severity;
            this.elementInfo = elementInfo;
            this.fontFamily = fontFamily;
            this.fontSize = fontSize;
            this.fontWeight = fontWeight;
            this.recommendation = recommendation;
            this.impactLevel = impactLevel;
        }

        // Getters
        public String getType() { return type; }
        public String getDescription() { return description; }
        public String getSeverity() { return severity; }
        public String getElementInfo() { return elementInfo; }
        public String getFontFamily() { return fontFamily; }
        public String getFontSize() { return fontSize; }
        public String getFontWeight() { return fontWeight; }
        public String getRecommendation() { return recommendation; }
        public String getImpactLevel() { return impactLevel; }
    }
}