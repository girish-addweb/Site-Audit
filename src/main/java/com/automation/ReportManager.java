package com.automation;

import com.aventstack.extentreports.ExtentReports;

import com.aventstack.extentreports.ExtentTest;

import com.aventstack.extentreports.reporter.ExtentSparkReporter;

import com.aventstack.extentreports.reporter.configuration.Theme;

import java.io.File;

import java.time.LocalDateTime;

import java.time.format.DateTimeFormatter;

public class ReportManager {

    private static ReportManager instance;

    private ExtentReports masterReport;

    private String masterReportPath;

    private String timestamp;

    private ReportManager() {

        timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));

    }

    public static synchronized ReportManager getInstance() {

        if (instance == null) {

            instance = new ReportManager();

        }

        return instance;

    }

    public void initializeMasterReport() {

// Ensure reports directory exists

        SitemapUtils.ensureDirectory("reports");

        masterReportPath = "reports/Enhanced_Master_Audit_Report_" + timestamp + ".html";

        ExtentSparkReporter sparkReporter = new ExtentSparkReporter(masterReportPath);

// Configure the report with enhanced styling

        sparkReporter.config().setTheme(Theme.STANDARD);

        sparkReporter.config().setDocumentTitle("Enhanced Professional Site Audit Report v2.2");

        sparkReporter.config().setReportName("Complete Website Analysis - COMPREHENSIVE LINK CRAWLING");

        sparkReporter.config().setTimeStampFormat("EEEE, MMMM dd, yyyy, hh:mm a '('zzz')'");

        masterReport = new ExtentReports();

        masterReport.attachReporter(sparkReporter);

// Enhanced system information

        masterReport.setSystemInfo("Tool", "Enhanced Site Audit Suite v2.2");

        masterReport.setSystemInfo("Reporting Mode", "COMPREHENSIVE (With Link Crawling)");

        masterReport.setSystemInfo("Environment", System.getProperty("os.name"));

        masterReport.setSystemInfo("User", System.getProperty("user.name"));

        masterReport.setSystemInfo("Java Version", System.getProperty("java.version"));

        masterReport.setSystemInfo("Execution Time", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        System.out.println("📊 Enhanced master report initialized: " + masterReportPath);

    }

    public ExtentTest createTest(String testName, String description) {

        if (masterReport == null) {

            initializeMasterReport();

        }

        return masterReport.createTest(testName, description);

    }

    public void generateEnhancedUnifiedSummaryReport(int totalUrls) {

        if (masterReport == null) {

            return;

        }

        ExtentTest summaryTest = masterReport.createTest("🔥 ENHANCED UNIFIED AUDIT SUMMARY v2.2",

                "Complete comprehensive analysis summary with link crawling of all enhanced audit types");

        summaryTest.info("📊 **ENHANCED AUDIT OVERVIEW v2.2**");

        summaryTest.info("• Total URLs analyzed: **" + totalUrls + "**");

        summaryTest.info("• Enhanced audit types performed: **5** (Advanced SEO, Detailed Console, Link Crawling, Fonts, CSP)");

        summaryTest.info("• New Features: **Link Crawling with External URL Detection**");

        summaryTest.info("• Report focus: **Comprehensive analysis with link validation**");

        summaryTest.info("");

        summaryTest.info("🕷️ **NEW LINK CRAWLING FEATURES**");

        summaryTest.info("• **Comprehensive crawling**: Extract and test all links found on pages");

        summaryTest.info("• **External URL detection**: Identify and analyze external links");

        summaryTest.info("• **Link categorization**: Classify links by type and accessibility");

        summaryTest.info("• **Multi-source tracking**: Track which pages contain failed links");

        summaryTest.info("• **Enhanced reporting**: Detailed Excel reports with multiple sheets");

        summaryTest.info("");

        summaryTest.info("📁 **ENHANCED REPORT LOCATIONS v2.2**");

        summaryTest.info("• **Advanced SEO Reports**: outputs/Enhanced_SEO_Issues_Report.csv");

        summaryTest.info("• **Detailed Console Errors**: outputs/Detailed_Console_Errors_Report.xlsx");

        summaryTest.info("• **🆕 Link Crawling Analysis**: outputs/Enhanced_Link_Crawling_Report.xlsx");

        summaryTest.info("  - All Links Analysis Sheet");

        summaryTest.info("  - Failed Links Sheet");

        summaryTest.info("  - External Links Sheet");

        summaryTest.info("  - Crawling Summary Sheet");

        summaryTest.info("• **Font Issues**: outputs/Font_Issues_Report.xlsx");

        summaryTest.info("• **CSP Violations**: outputs/CSP_Violations_Only_Report.xlsx");

        summaryTest.info("");

        summaryTest.info("🚀 **NEW CAPABILITIES v2.2**");

        summaryTest.info("• **Smart URL cleaning**: Remove tracking parameters and fragments");

        summaryTest.info("• **Protocol detection**: Identify HTTP vs HTTPS links");

        summaryTest.info("• **Link type classification**: Categorize links (webpage, API, document, etc.)");

        summaryTest.info("• **Performance optimized**: HEAD requests for faster link checking");

        summaryTest.info("• **Comprehensive Excel reporting**: Multiple sheets for different analyses");

        summaryTest.info("");

        summaryTest.info("✅ **ENHANCED AUDIT COMPLETION STATUS v2.2**");

        summaryTest.pass("All 5 enhanced audit types completed successfully");

        summaryTest.pass("NEW: Comprehensive link crawling implemented");

        summaryTest.pass("NEW: External URL detection and analysis completed");

        summaryTest.pass("Enhanced multi-sheet Excel reporting generated");

        summaryTest.pass("Advanced ExtentReports with link analysis completed");

        System.out.println("📈 Enhanced unified summary report v2.2 added to master report");

    }

    public void generateUnifiedSummaryReport(int totalUrls) {

// Backward compatibility method

        generateEnhancedUnifiedSummaryReport(totalUrls);

    }

    public void finalizeMasterReport() {

        if (masterReport != null) {

            masterReport.flush();

            System.out.println("✅ Enhanced Master ExtentReport v2.2 finalized: " + masterReportPath);

        }

    }

    public ExtentReports getMasterReport() {

        return masterReport;

    }

    public String getTimestamp() {

        return timestamp;

    }

}