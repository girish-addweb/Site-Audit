package com.automation;

import java.util.*;

public class AuditLauncher {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        System.out.println("==========================================================");
        System.out.println(" 🚀 ENHANCED SITE AUDIT SUITE v2.1 🚀 ");
        System.out.println("==========================================================");
        System.out.println(" Advanced Website Analysis & Fail-Only Reporting ");
        System.out.println("==========================================================");
        System.out.println("Available Enhanced Audits:");
        System.out.println("1. 🔍 Advanced SEO Audit (Enhanced with 15+ checks)");
        System.out.println("2. 🚨 Detailed Console Error Analysis (Full error breakdown)");
        System.out.println("3. 💔 Broken Link & Status Code Audit (Fail-only reporting)");
        System.out.println("4. 🎨 Font & Typography Audit (Issue-focused reporting)");
        System.out.println("5. 🛡️ CSP Security Audit (Violation-only reporting)");
        System.out.println("==========================================================");
        System.out.println("💡 NEW: Only failed/warning cases appear in reports!");
        System.out.println("📊 Enhanced: More detailed error analysis and SEO checks!");
        System.out.println("🕷️ Enhanced: Site crawling with 404 detection!");
        System.out.println("==========================================================");
        System.out.println("📋 SELECTION OPTIONS:");
        System.out.println("• Single audit: Enter one number (e.g., 1)");
        System.out.println("• Multiple audits: Enter comma-separated numbers (e.g., 1,2,5)");
        System.out.println("• All audits: Enter 'all' or '1,2,3,4,5'");
        System.out.println("==========================================================");
        System.out.print("Enter your choice(s): ");

        String choiceInput = scanner.nextLine().trim();
        List<Integer> selectedAudits = parseAuditChoices(choiceInput);

        if (selectedAudits.isEmpty()) {
            System.err.println("❌ Invalid selection. Please enter valid audit numbers (1-5).");
            scanner.close();
            return;
        }

        // Display selected audits
        System.out.println("\n✅ Selected Audits:");
        for (int choice : selectedAudits) {
            System.out.println("   " + getAuditName(choice));
        }

        System.out.println("\n🕷️ INPUT MODE OPTIONS:");
        System.out.println("1. 📄 Sitemap URL(s) - Extract URLs from XML sitemaps");
        System.out.println("2. 🔗 Individual Page URL(s) - Test specific page URLs");
        System.out.println("3. 🕷️ Site Crawling - Discover URLs by crawling website");
        System.out.print("Enter option (1, 2, or 3): ");

        int urlMode = scanner.nextInt();
        scanner.nextLine();

        // Collect URLs to test
        List<String> testUrls = new ArrayList<>();

        if (urlMode == 1) {
            System.out.print("Enter sitemap URL(s) (comma-separated): ");
            String sitesString = scanner.nextLine();
            List<String> sitemapUrls = Arrays.asList(sitesString.split("\\s*,\\s*"));

            System.out.println("\n🔄 Processing sitemaps...");
            for (String sitemap : sitemapUrls) {
                List<String> extractedUrls = SitemapUtils.extractUrlsFromSitemap(sitemap);
                testUrls.addAll(extractedUrls);
            }
            System.out.println("✅ Collected " + testUrls.size() + " URLs from " + sitemapUrls.size() + " sitemap(s).");

        } else if (urlMode == 2) {
            System.out.print("Enter page URL(s) (comma-separated): ");
            String pagesString = scanner.nextLine();
            testUrls = new ArrayList<>(Arrays.asList(pagesString.split("\\s*,\\s*")));
            System.out.println("\n🔄 Preparing to audit " + testUrls.size() + " individual URL(s).");

        } else if (urlMode == 3) {
            System.out.print("Enter base URL to crawl (e.g., https://example.com): ");
            String baseUrl = scanner.nextLine().trim();

            System.out.print("Enter maximum pages to crawl (default: 100): ");
            String maxPagesInput = scanner.nextLine().trim();
            int maxPages = maxPagesInput.isEmpty() ? 100 : Integer.parseInt(maxPagesInput);

            System.out.print("Enter crawl depth limit (default: 3): ");
            String depthInput = scanner.nextLine().trim();
            int maxDepth = depthInput.isEmpty() ? 3 : Integer.parseInt(depthInput);

            System.out.println("\n🕷️ Starting site crawling...");
            System.out.println("   Base URL: " + baseUrl);
            System.out.println("   Max Pages: " + maxPages);
            System.out.println("   Max Depth: " + maxDepth);

            SiteCrawler crawler = new SiteCrawler(baseUrl, maxPages, maxDepth);
            testUrls = crawler.crawlSite();

            System.out.println("✅ Site crawling completed!");
            System.out.println("📊 Discovered " + testUrls.size() + " URLs");
            System.out.println("📊 Found " + crawler.getBrokenLinksCount() + " broken links during crawling");

        } else {
            System.err.println("❌ Invalid option.");
            scanner.close();
            return;
        }

        if (testUrls.isEmpty()) {
            System.err.println("❌ No valid URLs found to audit!");
            scanner.close();
            return;
        }

        try {
            // Initialize master report for unified reporting
            ReportManager.getInstance().initializeMasterReport();

            System.out.println("\n🔥 Running Selected Enhanced Audits...");
            System.out.println(" This will perform " + selectedAudits.size() + " enhanced audit(s) with fail-only reporting.");
            System.out.println(" Please wait as this may take several minutes for large sites...\n");

            // Run selected audits
            int auditCounter = 1;
            for (int choice : selectedAudits) {
                System.out.println("🔍 [" + auditCounter + "/" + selectedAudits.size() + "] " + getAuditName(choice) + "...");

                switch (choice) {
                    case 1:
                        EnhancedSeoCrawler.runAudit(testUrls);
                        break;
                    case 2:
                        DetailedConsoleErrorLogger.runAudit(testUrls);
                        break;
                    case 3:
                        FailOnlyStatusChecker.runAudit(testUrls);
                        break;
                    case 4:
                        IssueOnlyFontsAudit.runAudit(testUrls);
                        break;
                    case 5:
                        ViolationOnlyCSPChecker.runAudit(testUrls);
                        break;
                }
                auditCounter++;
            }

            // Generate unified summary report for selected audits
            System.out.println("📊 Generating enhanced unified audit report for selected audits...");
            generateCustomSummaryReport(selectedAudits, testUrls.size());

            // Finalize reports
            ReportManager.getInstance().finalizeMasterReport();

            System.out.println("\n✅ Enhanced audit completed successfully!");
            System.out.println("📁 Reports generated (FAIL-ONLY REPORTING):");
            System.out.println(" 📊 Issue reports: 'outputs/' folder");
            System.out.println(" 📈 Enhanced ExtentReports: 'reports/' folder");
            System.out.println(" 🔥 CUSTOM UNIFIED REPORT: 'reports/Enhanced_Master_Audit_Report.html'");

            System.out.println("\n📋 COMPLETED AUDITS SUMMARY:");
            for (int choice : selectedAudits) {
                System.out.println("   ✓ " + getAuditName(choice));
            }

            if (urlMode == 3) {
                System.out.println("\n🕷️ SITE CRAWLING SUMMARY:");
                System.out.println("   ✓ Crawled and discovered " + testUrls.size() + " pages");
                System.out.println("   ✓ 404 detection included in crawling process");
            }

            System.out.println("\n🎉 Thank you for using Enhanced Site Audit Suite v2.1!");

        } catch (Exception e) {
            System.err.println("❌ Error during audit: " + e.getMessage());
            e.printStackTrace();
        }

        scanner.close();
    }

    /**
     * Parse user input for audit choices
     * @param input User input string (e.g., "1,2,5" or "all" or "3")
     * @return List of selected audit numbers
     */
    private static List<Integer> parseAuditChoices(String input) {
        List<Integer> choices = new ArrayList<>();

        if (input.equalsIgnoreCase("all")) {
            choices.addAll(Arrays.asList(1, 2, 3, 4, 5));
            return choices;
        }

        try {
            String[] parts = input.split("\\s*,\\s*");
            for (String part : parts) {
                int choice = Integer.parseInt(part.trim());
                if (choice >= 1 && choice <= 5) {
                    if (!choices.contains(choice)) { // Avoid duplicates
                        choices.add(choice);
                    }
                } else {
                    System.err.println("⚠️ Warning: Invalid audit number '" + choice + "' ignored. Valid range: 1-5");
                }
            }
        } catch (NumberFormatException e) {
            System.err.println("❌ Error parsing audit choices: " + input);
        }

        // Sort choices for consistent execution order
        Collections.sort(choices);
        return choices;
    }

    /**
     * Get audit name by number
     * @param auditNumber The audit number (1-5)
     * @return Audit name string
     */
    private static String getAuditName(int auditNumber) {
        switch (auditNumber) {
            case 1: return "🔍 Advanced SEO Audit";
            case 2: return "🚨 Detailed Console Error Analysis";
            case 3: return "💔 Broken Link & Status Code Audit";
            case 4: return "🎨 Font & Typography Audit";
            case 5: return "🛡️ CSP Security Audit";
            default: return "Unknown Audit";
        }
    }

    /**
     * Generate custom summary report for selected audits only
     * @param selectedAudits List of selected audit numbers
     * @param totalUrls Total number of URLs processed
     */
    private static void generateCustomSummaryReport(List<Integer> selectedAudits, int totalUrls) {
        ReportManager reportManager = ReportManager.getInstance();

        // Create custom summary based on selected audits
        StringBuilder auditList = new StringBuilder();
        StringBuilder reportFiles = new StringBuilder();

        for (int audit : selectedAudits) {
            switch (audit) {
                case 1:
                    auditList.append("Advanced SEO, ");
                    reportFiles.append("• **Advanced SEO Reports**: outputs/Enhanced_SEO_Issues_Report.csv\n");
                    break;
                case 2:
                    auditList.append("Detailed Console Errors, ");
                    reportFiles.append("• **Detailed Console Errors**: outputs/Detailed_Console_Errors_Report.xlsx\n");
                    break;
                case 3:
                    auditList.append("Broken Links, ");
                    reportFiles.append("• **Failed Status Codes**: outputs/Failed_URLs_Report.xlsx\n");
                    break;
                case 4:
                    auditList.append("Font Issues, ");
                    reportFiles.append("• **Font Issues**: outputs/Font_Issues_Report.xlsx\n");
                    break;
                case 5:
                    auditList.append("CSP Violations, ");
                    reportFiles.append("• **CSP Violations**: outputs/CSP_Violations_Only_Report.xlsx\n");
                    break;
            }
        }

        // Remove trailing comma and space
        if (auditList.length() > 2) {
            auditList.setLength(auditList.length() - 2);
        }

        // Generate custom unified summary
        var summaryTest = reportManager.createTest("🔥 CUSTOM UNIFIED AUDIT SUMMARY",
                "Complete fail-only analysis summary of selected audit types");

        summaryTest.info("📊 **CUSTOM AUDIT OVERVIEW**");
        summaryTest.info("• Total URLs analyzed: **" + totalUrls + "**");
        summaryTest.info("• Selected audit types: **" + selectedAudits.size() + "** (" + auditList.toString() + ")");
        summaryTest.info("• Reporting mode: **FAIL-ONLY** (Only issues and warnings shown)");
        summaryTest.info("• Report focus: **Problem identification and resolution**");
        summaryTest.info("• URL Discovery: **Enhanced with site crawling capability**");
        summaryTest.info("");

        summaryTest.info("🚨 **FAIL-ONLY REPORTING BENEFITS**");
        summaryTest.info("• **Noise reduction**: Only problematic pages shown");
        summaryTest.info("• **Action-focused**: Clear list of issues to fix");
        summaryTest.info("• **Efficiency**: Faster report review and prioritization");
        summaryTest.info("• **Quality assurance**: Zero tolerance for common issues");
        summaryTest.info("• **404 Detection**: Proactive broken link discovery");
        summaryTest.info("");

        summaryTest.info("📁 **SELECTED AUDIT REPORT LOCATIONS**");
        summaryTest.info(reportFiles.toString().trim());
        summaryTest.info("");

        summaryTest.info("✅ **CUSTOM AUDIT COMPLETION STATUS**");
        summaryTest.pass("Selected " + selectedAudits.size() + " audit types completed successfully");
        summaryTest.pass("Fail-only reporting implemented across all selected modules");
        summaryTest.pass("Detailed issue analysis and categorization completed");
        summaryTest.pass("Enhanced ExtentReports with actionable insights generated");
        summaryTest.pass("Site crawling with 404 detection capability enabled");

        System.out.println("📈 Custom unified summary report added to master report");
    }
}