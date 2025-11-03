package com.automation;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.aventstack.extentreports.reporter.configuration.Theme;
import org.apache.commons.csv.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.ArrayList;

public class EnhancedSeoCrawler {

    public static void runAudit(List<String> testUrls) {
        try {
            // Ensure directories exist
            SitemapUtils.ensureOutputsDirectory();
            SitemapUtils.ensureReportsDirectory();

            // Set ChromeDriver path
            System.setProperty("Webdriver.chrome.driver", System.getProperty("user.dir") + "/chromedriver");

            ChromeOptions options = new ChromeOptions();
            options.addArguments("--headless");
            options.addArguments("--disable-gpu");
            options.addArguments("--no-sandbox");
            options.addArguments("--window-size=1920,1080");
            options.addArguments("--disable-dev-shm-usage");

            // Initialize individual SEO ExtentReport
            String reportPath = "reports/Enhanced_SEO_Issues_Report_" + ReportManager.getInstance().getTimestamp() + ".html";
            ExtentSparkReporter sparkReporter = new ExtentSparkReporter(reportPath);
            sparkReporter.config().setTheme(Theme.STANDARD);
            sparkReporter.config().setDocumentTitle("Enhanced SEO Issues Report - FAIL ONLY");
            sparkReporter.config().setReportName("Advanced SEO Analysis - Issues & Warnings Only");

            ExtentReports seoExtent = new ExtentReports();
            seoExtent.attachReporter(sparkReporter);
            seoExtent.setSystemInfo("Audit Type", "Enhanced SEO Analysis (Fail-Only)");
            seoExtent.setSystemInfo("Total URLs", String.valueOf(testUrls.size()));

            String csvFile = "outputs/Enhanced_SEO_Issues_Report_" + ReportManager.getInstance().getTimestamp() + ".csv";

            System.out.println("🔍 Starting Enhanced SEO audit for " + testUrls.size() + " URL(s) - FAIL-ONLY REPORTING");

            if (testUrls.isEmpty()) {
                System.err.println("❌ No valid URLs found for SEO audit");
                return;
            }

            // Enhanced CSV headers with new checks
            try (CSVPrinter csv = new CSVPrinter(
                    new OutputStreamWriter(new FileOutputStream(csvFile), StandardCharsets.UTF_8),
                    CSVFormat.DEFAULT.withHeader(
                            "URL", "Issue_Type", "Issue_Description", "Severity_Score", "Recommendation",
                            "Title_Issues", "Meta_Issues", "Heading_Issues", "Image_Issues", "Technical_Issues",
                            "OpenGraph_Issues", "Twitter_Card_Issues", "Schema_Issues", "Performance_Issues"))) {

                WebDriver driver = new ChromeDriver(options);
                driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(30));

                // Create master report entry
                ExtentTest masterSeoTest = ReportManager.getInstance().createTest(
                        "🔍 Enhanced SEO Audit", "Advanced SEO analysis with fail-only reporting of " + testUrls.size() + " URL(s)");

                int processedCount = 0;
                int totalIssues = 0;
                int criticalIssues = 0;
                int pagesWithIssues = 0;

                for (String url : testUrls) {
                    processedCount++;
                    System.out.println("🔍 Enhanced SEO Analysis (" + processedCount + "/" + testUrls.size() + "): " + url);

                    List<SEOIssue> pageIssues = new ArrayList<>();

                    try {
                        driver.navigate().to(url);
                        Thread.sleep(2000); // Allow page to load

                        // Run enhanced SEO checks
                        pageIssues.addAll(checkTitleIssues(driver));
                        pageIssues.addAll(checkMetaDescriptionIssues(driver));
                        pageIssues.addAll(checkHeadingIssues(driver));
                        pageIssues.addAll(checkImageIssues(driver));
                        pageIssues.addAll(checkCanonicalIssues(driver));
                        pageIssues.addAll(checkOpenGraphIssues(driver));
                        pageIssues.addAll(checkTwitterCardIssues(driver));
                        pageIssues.addAll(checkSchemaMarkupIssues(driver));
                        pageIssues.addAll(checkTechnicalSEOIssues(driver));
                        pageIssues.addAll(checkPerformanceIssues(driver));
                        pageIssues.addAll(checkContentQualityIssues(driver));

                        // FAIL-ONLY REPORTING: Only log pages with issues
                        if (!pageIssues.isEmpty()) {
                            pagesWithIssues++;

                            ExtentTest pageTest = seoExtent.createTest("SEO Issues: " + SitemapUtils.truncateText(url, 50),
                                    "Issues found on: " + url);

                            pageTest.warning("⚠️ Found " + pageIssues.size() + " SEO issues on this page");

                            for (SEOIssue issue : pageIssues) {
                                totalIssues++;

                                if (issue.getSeverityScore() >= 85) {
                                    criticalIssues++;
                                    pageTest.fail("❌ CRITICAL: " + issue.getDescription());
                                } else if (issue.getSeverityScore() >= 65) {
                                    pageTest.warning("⚠️ HIGH: " + issue.getDescription());
                                } else {
                                    pageTest.info("ℹ️ MEDIUM: " + issue.getDescription());
                                }

                                // Write detailed issue to CSV
                                csv.printRecord(
                                        url,
                                        issue.getType(),
                                        issue.getDescription(),
                                        issue.getSeverityScore(),
                                        issue.getRecommendation(),
                                        issue.getCategoryDetails("title"),
                                        issue.getCategoryDetails("meta"),
                                        issue.getCategoryDetails("heading"),
                                        issue.getCategoryDetails("image"),
                                        issue.getCategoryDetails("technical"),
                                        issue.getCategoryDetails("opengraph"),
                                        issue.getCategoryDetails("twitter"),
                                        issue.getCategoryDetails("schema"),
                                        issue.getCategoryDetails("performance")
                                );
                                csv.flush();
                            }
                        }

                    } catch (Exception ex) {
                        System.err.println("❌ Error auditing " + url + ": " + ex.getMessage());

                        // Log as critical issue
                        ExtentTest pageTest = seoExtent.createTest("ERROR: " + SitemapUtils.truncateText(url, 50),
                                "Error accessing: " + url);
                        pageTest.fail("❌ CRITICAL ERROR: " + ex.getMessage());

                        csv.printRecord(url, "ACCESS_ERROR", "Failed to access page: " + ex.getMessage(), 100,
                                "Check URL accessibility and server response", "", "", "", "", "", "", "", "", "");
                        csv.flush();

                        totalIssues++;
                        criticalIssues++;
                        pagesWithIssues++;
                    }
                }

                driver.quit();

                // Update master report with fail-only summary
                masterSeoTest.info("**Enhanced SEO Audit Summary (FAIL-ONLY):**");
                masterSeoTest.info("• Total URLs processed: " + processedCount);
                masterSeoTest.info("• Pages with SEO issues: " + pagesWithIssues + " (" +
                        Math.round((pagesWithIssues * 100.0) / processedCount) + "%)");
                masterSeoTest.info("• Total issues found: " + totalIssues);
                masterSeoTest.info("• Critical issues: " + criticalIssues);
                masterSeoTest.info("• Clean pages (no issues): " + (processedCount - pagesWithIssues));

                if (totalIssues == 0) {
                    masterSeoTest.pass("🎉 No SEO issues found on any page!");
                } else if (criticalIssues > (totalIssues * 0.3)) {
                    masterSeoTest.fail("❌ High number of critical SEO issues found (" + criticalIssues + ")");
                } else {
                    masterSeoTest.warning("⚠️ " + totalIssues + " SEO issues found across " + pagesWithIssues + " pages");
                }
            }

            seoExtent.flush();
            System.out.println("\n✅ Enhanced SEO audit completed!");
            System.out.println("📊 FAIL-ONLY CSV report: " + csvFile);
            System.out.println("📊 Enhanced ExtentReport: " + reportPath);

        } catch (Exception e) {
            System.err.println("❌ Error during enhanced SEO audit: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // Enhanced SEO check methods
    private static List<SEOIssue> checkTitleIssues(WebDriver driver) {
        List<SEOIssue> issues = new ArrayList<>();
        String title = driver.getTitle();

        if (title == null || title.trim().isEmpty()) {
            issues.add(new SEOIssue("TITLE_MISSING", "Page title is missing", 100,
                    "Add a descriptive, unique title tag to every page"));
        } else if (title.length() > 60) {
            issues.add(new SEOIssue("TITLE_TOO_LONG", "Title is too long (" + title.length() + " characters)", 75,
                    "Keep title under 60 characters for optimal search result display"));
        } else if (title.length() < 30) {
            issues.add(new SEOIssue("TITLE_TOO_SHORT", "Title is too short (" + title.length() + " characters)", 65,
                    "Expand title to 30-60 characters for better SEO value"));
        }

        // Check for duplicate words
        String[] words = title.toLowerCase().split("\\s+");
        for (int i = 0; i < words.length; i++) {
            for (int j = i + 1; j < words.length; j++) {
                if (words[i].equals(words[j]) && words[i].length() > 3) {
                    issues.add(new SEOIssue("TITLE_DUPLICATE_WORDS", "Title contains duplicate words", 45,
                            "Remove duplicate words from title for better readability"));
                    break;
                }
            }
        }

        return issues;
    }

    private static List<SEOIssue> checkMetaDescriptionIssues(WebDriver driver) {
        List<SEOIssue> issues = new ArrayList<>();
        List<WebElement> metaDescs = driver.findElements(By.cssSelector("meta[name='description']"));

        if (metaDescs.isEmpty()) {
            issues.add(new SEOIssue("META_DESC_MISSING", "Meta description is missing", 85,
                    "Add a compelling meta description (150-165 characters)"));
        } else {
            String content = metaDescs.get(0).getAttribute("content");
            if (content == null || content.trim().isEmpty()) {
                issues.add(new SEOIssue("META_DESC_EMPTY", "Meta description is empty", 85,
                        "Provide a descriptive meta description"));
            } else if (content.length() > 165) {
                issues.add(new SEOIssue("META_DESC_TOO_LONG", "Meta description is too long (" + content.length() + " chars)", 65,
                        "Shorten meta description to 150-165 characters"));
            } else if (content.length() < 120) {
                issues.add(new SEOIssue("META_DESC_TOO_SHORT", "Meta description is too short (" + content.length() + " chars)", 55,
                        "Expand meta description to 150-165 characters for better SERP display"));
            }
        }

        return issues;
    }

    private static List<SEOIssue> checkHeadingIssues(WebDriver driver) {
        List<SEOIssue> issues = new ArrayList<>();
        List<WebElement> h1s = driver.findElements(By.tagName("h1"));

        if (h1s.isEmpty()) {
            issues.add(new SEOIssue("H1_MISSING", "H1 heading is missing", 85,
                    "Add a descriptive H1 heading to the page"));
        } else if (h1s.size() > 1) {
            issues.add(new SEOIssue("MULTIPLE_H1", "Multiple H1 headings found (" + h1s.size() + ")", 65,
                    "Use only one H1 per page, use H2-H6 for subheadings"));
        }

        // Check heading hierarchy
        List<WebElement> allHeadings = driver.findElements(By.cssSelector("h1,h2,h3,h4,h5,h6"));
        if (allHeadings.size() > 1) {
            for (int i = 1; i < allHeadings.size(); i++) {
                int currentLevel = Integer.parseInt(allHeadings.get(i).getTagName().substring(1));
                int previousLevel = Integer.parseInt(allHeadings.get(i-1).getTagName().substring(1));

                if (currentLevel - previousLevel > 1) {
                    issues.add(new SEOIssue("HEADING_HIERARCHY_BROKEN", "Heading hierarchy is broken (skipped levels)", 55,
                            "Maintain proper heading hierarchy (H1 > H2 > H3, etc.)"));
                    break;
                }
            }
        }

        return issues;
    }

    private static List<SEOIssue> checkImageIssues(WebDriver driver) {
        List<SEOIssue> issues = new ArrayList<>();
        List<WebElement> imagesWithoutAlt = driver.findElements(By.cssSelector("img:not([alt]), img[alt='']"));

        if (!imagesWithoutAlt.isEmpty()) {
            issues.add(new SEOIssue("IMAGES_MISSING_ALT", imagesWithoutAlt.size() + " images missing alt text", 75,
                    "Add descriptive alt text to all images for accessibility and SEO"));
        }

        // Check for large images (basic check)
        List<WebElement> allImages = driver.findElements(By.tagName("img"));
        for (WebElement img : allImages) {
            String src = img.getAttribute("src");
            if (src != null && src.toLowerCase().matches(".*\\.(jpg|jpeg|png)$")) {
                // This is a simplified check - in practice you'd check actual file sizes
                issues.add(new SEOIssue("IMAGE_OPTIMIZATION_NEEDED", "Consider optimizing images for web", 45,
                        "Compress images and use modern formats (WebP) for better performance"));
                break; // Only report once per page
            }
        }

        return issues;
    }

    private static List<SEOIssue> checkCanonicalIssues(WebDriver driver) {
        List<SEOIssue> issues = new ArrayList<>();
        List<WebElement> canonicals = driver.findElements(By.cssSelector("link[rel='canonical']"));

        if (canonicals.isEmpty()) {
            issues.add(new SEOIssue("CANONICAL_MISSING", "Canonical URL is missing", 65,
                    "Add canonical URL to prevent duplicate content issues"));
        } else if (canonicals.size() > 1) {
            issues.add(new SEOIssue("MULTIPLE_CANONICALS", "Multiple canonical URLs found", 75,
                    "Use only one canonical URL per page"));
        }

        return issues;
    }

    private static List<SEOIssue> checkOpenGraphIssues(WebDriver driver) {
        List<SEOIssue> issues = new ArrayList<>();
        List<WebElement> ogTitle = driver.findElements(By.cssSelector("meta[property='og:title']"));
        List<WebElement> ogDesc = driver.findElements(By.cssSelector("meta[property='og:description']"));
        List<WebElement> ogImage = driver.findElements(By.cssSelector("meta[property='og:image']"));

        if (ogTitle.isEmpty()) {
            issues.add(new SEOIssue("OG_TITLE_MISSING", "Open Graph title missing", 45,
                    "Add og:title for better social media sharing"));
        }

        if (ogDesc.isEmpty()) {
            issues.add(new SEOIssue("OG_DESCRIPTION_MISSING", "Open Graph description missing", 45,
                    "Add og:description for better social media sharing"));
        }

        if (ogImage.isEmpty()) {
            issues.add(new SEOIssue("OG_IMAGE_MISSING", "Open Graph image missing", 45,
                    "Add og:image for better social media sharing"));
        }

        return issues;
    }

    private static List<SEOIssue> checkTwitterCardIssues(WebDriver driver) {
        List<SEOIssue> issues = new ArrayList<>();
        List<WebElement> twitterCard = driver.findElements(By.cssSelector("meta[name='twitter:card']"));

        if (twitterCard.isEmpty()) {
            issues.add(new SEOIssue("TWITTER_CARD_MISSING", "Twitter Card meta tags missing", 35,
                    "Add Twitter Card tags for better Twitter sharing"));
        }

        return issues;
    }

    private static List<SEOIssue> checkSchemaMarkupIssues(WebDriver driver) {
        List<SEOIssue> issues = new ArrayList<>();
        List<WebElement> jsonLd = driver.findElements(By.cssSelector("script[type='application/ld+json']"));
        List<WebElement> microdata = driver.findElements(By.cssSelector("[itemtype]"));

        if (jsonLd.isEmpty() && microdata.isEmpty()) {
            issues.add(new SEOIssue("SCHEMA_MISSING", "Structured data (Schema.org) missing", 55,
                    "Add JSON-LD structured data for rich snippets"));
        }

        return issues;
    }

    private static List<SEOIssue> checkTechnicalSEOIssues(WebDriver driver) {
        List<SEOIssue> issues = new ArrayList<>();

        // Check viewport meta tag
        List<WebElement> viewport = driver.findElements(By.cssSelector("meta[name='viewport']"));
        if (viewport.isEmpty()) {
            issues.add(new SEOIssue("VIEWPORT_MISSING", "Viewport meta tag missing", 65,
                    "Add viewport meta tag for mobile responsiveness"));
        }

        // Check robots meta tag for noindex
        List<WebElement> robots = driver.findElements(By.cssSelector("meta[name='robots']"));
        for (WebElement robot : robots) {
            String content = robot.getAttribute("content");
            if (content != null && content.toLowerCase().contains("noindex")) {
                issues.add(new SEOIssue("ROBOTS_NOINDEX", "Page is set to noindex", 90,
                        "Remove noindex directive if page should be indexed"));
            }
        }

        return issues;
    }

    private static List<SEOIssue> checkPerformanceIssues(WebDriver driver) {
        List<SEOIssue> issues = new ArrayList<>();

        try {
            JavascriptExecutor js = (JavascriptExecutor) driver;
            Object timing = js.executeScript("return window.performance.timing");

            if (timing != null) {
                // Basic performance check - in practice you'd use Lighthouse API
                issues.add(new SEOIssue("PERFORMANCE_CHECK_NEEDED", "Consider running detailed performance audit", 25,
                        "Use tools like Lighthouse to check Core Web Vitals"));
            }
        } catch (Exception e) {
            // Performance timing not available
        }

        return issues;
    }

    private static List<SEOIssue> checkContentQualityIssues(WebDriver driver) {
        List<SEOIssue> issues = new ArrayList<>();

        try {
            String bodyText = driver.findElement(By.tagName("body")).getText();
            int wordCount = bodyText.split("\\s+").length;

            if (wordCount < 300) {
                issues.add(new SEOIssue("CONTENT_TOO_SHORT", "Page content is very short (" + wordCount + " words)", 55,
                        "Add more valuable content (aim for 300+ words)"));
            }
        } catch (Exception e) {
            // Could not analyze content
        }

        return issues;
    }

    // Inner class for SEO issues
    private static class SEOIssue {
        private String type;
        private String description;
        private int severityScore;
        private String recommendation;

        public SEOIssue(String type, String description, int severityScore, String recommendation) {
            this.type = type;
            this.description = description;
            this.severityScore = severityScore;
            this.recommendation = recommendation;
        }

        public String getType() { return type; }
        public String getDescription() { return description; }
        public int getSeverityScore() { return severityScore; }
        public String getRecommendation() { return recommendation; }

        public String getCategoryDetails(String category) {
            // Return category-specific details for CSV columns
            if (type.toLowerCase().contains(category.toLowerCase())) {
                return description;
            }
            return "";
        }
    }
}