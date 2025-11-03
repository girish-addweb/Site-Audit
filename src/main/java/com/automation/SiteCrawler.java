package com.automation;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class SiteCrawler {
    private final String baseUrl;
    private final String baseDomain;
    private final int maxPages;
    private final int maxDepth;
    private final Set<String> visitedUrls;
    private final Set<String> discoveredUrls;
    private final Queue<CrawlItem> crawlQueue;
    private final List<BrokenLink> brokenLinks;
    private final Map<String, Integer> statusCounts;

    public SiteCrawler(String baseUrl, int maxPages, int maxDepth) {
        this.baseUrl = normalizeUrl(baseUrl);
        this.baseDomain = extractDomain(this.baseUrl);
        this.maxPages = maxPages;
        this.maxDepth = maxDepth;
        this.visitedUrls = ConcurrentHashMap.newKeySet();
        this.discoveredUrls = ConcurrentHashMap.newKeySet();
        this.crawlQueue = new LinkedList<>();
        this.brokenLinks = new ArrayList<>();
        this.statusCounts = new ConcurrentHashMap<>();
    }

    /**
     * Main crawling method
     * @return List of discovered URLs
     */
    public List<String> crawlSite() {
        System.out.println("🕷️ Starting site crawling from: " + baseUrl);

        // Initialize ChromeDriver
        System.setProperty("Webdriver.chrome.driver", System.getProperty("user.dir") + "/chromedriver");
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--headless");
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-dev-shm-usage");
        options.addArguments("--disable-images");
        options.addArguments("--disable-javascript");

        WebDriver driver = new ChromeDriver(options);
        driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(30));
        driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(5));

        try {
            // Add initial URL to queue
            crawlQueue.offer(new CrawlItem(baseUrl, 0));

            while (!crawlQueue.isEmpty() && discoveredUrls.size() < maxPages) {
                CrawlItem currentItem = crawlQueue.poll();

                if (currentItem.depth > maxDepth || visitedUrls.contains(currentItem.url)) {
                    continue;
                }

                System.out.println("🕷️ Crawling [" + (visitedUrls.size() + 1) + "/" + maxPages + "] " +
                        "Depth " + currentItem.depth + ": " +
                        SitemapUtils.truncateText(currentItem.url, 60));

                // Check URL status first
                URLStatus urlStatus = checkUrlStatus(currentItem.url);
                statusCounts.put(String.valueOf(urlStatus.statusCode),
                        statusCounts.getOrDefault(String.valueOf(urlStatus.statusCode), 0) + 1);

                visitedUrls.add(currentItem.url);

                if (urlStatus.statusCode == 200) {
                    discoveredUrls.add(currentItem.url);

                    // Only crawl further if page is accessible
                    try {
                        driver.get(currentItem.url);
                        Thread.sleep(1000); // Brief pause

                        // Extract links from the page
                        List<String> pageLinks = extractLinksFromPage(driver, currentItem.url);

                        // Add valid links to crawl queue
                        for (String link : pageLinks) {
                            if (shouldCrawlUrl(link) && !visitedUrls.contains(link)) {
                                crawlQueue.offer(new CrawlItem(link, currentItem.depth + 1));
                            }
                        }

                    } catch (Exception e) {
                        System.out.println("❌ Error crawling page: " + e.getMessage());
                    }

                } else {
                    // Log broken/problematic URLs
                    brokenLinks.add(new BrokenLink(currentItem.url, urlStatus.statusCode,
                            getStatusDescription(urlStatus.statusCode), currentItem.depth));

                    if (urlStatus.statusCode == 404) {
                        System.out.println("🚫 404 Found: " + currentItem.url);
                    } else if (urlStatus.statusCode >= 400) {
                        System.out.println("⚠️ Error " + urlStatus.statusCode + ": " + currentItem.url);
                    }
                }

                // Progress update
                if (discoveredUrls.size() % 10 == 0) {
                    System.out.println("📊 Progress: " + discoveredUrls.size() + " valid URLs discovered, " +
                            brokenLinks.size() + " broken links found");
                }
            }

        } finally {
            driver.quit();
        }

        // Print crawling summary
        printCrawlingSummary();

        return new ArrayList<>(discoveredUrls);
    }

    /**
     * Extract links from the current page
     */
    private List<String> extractLinksFromPage(WebDriver driver, String currentUrl) {
        List<String> links = new ArrayList<>();

        try {
            // Find all anchor tags
            List<WebElement> anchorElements = driver.findElements(By.tagName("a"));

            for (WebElement anchor : anchorElements) {
                String href = anchor.getAttribute("href");
                if (href != null && !href.trim().isEmpty()) {
                    String absoluteUrl = resolveAbsoluteUrl(href, currentUrl);
                    if (absoluteUrl != null) {
                        links.add(absoluteUrl);
                    }
                }
            }

        } catch (Exception e) {
            System.out.println("⚠️ Error extracting links from: " + currentUrl);
        }

        return links;
    }

    /**
     * Check if URL should be crawled
     */
    private boolean shouldCrawlUrl(String url) {
        if (url == null || url.trim().isEmpty()) return false;

        // Must be same domain
        if (!url.toLowerCase().contains(baseDomain.toLowerCase())) return false;

        // Skip certain file types
        String lowerUrl = url.toLowerCase();
        if (lowerUrl.matches(".*\\.(pdf|jpg|jpeg|png|gif|svg|css|js|zip|doc|docx|xls|xlsx|mp4|avi|mov)$")) {
            return false;
        }

        // Skip anchors and parameters for basic crawling
        if (url.contains("#")) {
            url = url.substring(0, url.indexOf("#"));
        }

        // Skip mailto, tel, javascript links
        if (lowerUrl.startsWith("mailto:") || lowerUrl.startsWith("tel:") || lowerUrl.startsWith("javascript:")) {
            return false;
        }

        return true;
    }

    /**
     * Check URL status code
     */
    private URLStatus checkUrlStatus(String urlString) {
        URLStatus status = new URLStatus();

        try {
            URL url = new URL(urlString);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("HEAD"); // Use HEAD for faster checking
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (compatible; SiteAuditBot/2.1; +https://example.com/bot)");

            connection.connect();
            status.statusCode = connection.getResponseCode();

        } catch (Exception e) {
            status.statusCode = -1; // Connection error
        }

        return status;
    }

    /**
     * Resolve relative URLs to absolute URLs
     */
    private String resolveAbsoluteUrl(String href, String currentUrl) {
        try {
            if (href.startsWith("http://") || href.startsWith("https://")) {
                return href;
            }

            URL current = new URL(currentUrl);
            URL resolved = new URL(current, href);
            return resolved.toString();

        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Extract domain from URL
     */
    private String extractDomain(String url) {
        try {
            URL urlObj = new URL(url);
            return urlObj.getHost();
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Normalize URL (remove trailing slash, etc.)
     */
    private String normalizeUrl(String url) {
        if (url.endsWith("/")) {
            return url.substring(0, url.length() - 1);
        }
        return url;
    }

    /**
     * Get description for HTTP status code
     */
    private String getStatusDescription(int statusCode) {
        switch (statusCode) {
            case 200: return "OK";
            case 301: return "Moved Permanently";
            case 302: return "Found (Temporary Redirect)";
            case 403: return "Forbidden";
            case 404: return "Not Found";
            case 500: return "Internal Server Error";
            case 502: return "Bad Gateway";
            case 503: return "Service Unavailable";
            case -1: return "Connection Error";
            default: return "HTTP " + statusCode;
        }
    }

    /**
     * Print crawling summary
     */
    private void printCrawlingSummary() {
        System.out.println("\n🕷️ ============ SITE CRAWLING SUMMARY ============");
        System.out.println("📊 Total URLs discovered: " + discoveredUrls.size());
        System.out.println("🚫 Broken links found: " + brokenLinks.size());
        System.out.println("📄 Pages visited: " + visitedUrls.size());

        if (!brokenLinks.isEmpty()) {
            System.out.println("\n🚫 BROKEN LINKS DETAILS:");
            brokenLinks.forEach(broken ->
                    System.out.println("   " + broken.statusCode + " - " + SitemapUtils.truncateText(broken.url, 70))
            );
        }

        System.out.println("\n📈 STATUS CODE DISTRIBUTION:");
        statusCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(entry -> System.out.println("   " + entry.getKey() + ": " + entry.getValue() + " URLs"));

        System.out.println("===============================================\n");
    }

    /**
     * Get count of broken links found during crawling
     */
    public int getBrokenLinksCount() {
        return brokenLinks.size();
    }

    /**
     * Get list of broken links found
     */
    public List<BrokenLink> getBrokenLinks() {
        return new ArrayList<>(brokenLinks);
    }

    /**
     * Inner class for crawl queue items
     */
    private static class CrawlItem {
        final String url;
        final int depth;

        CrawlItem(String url, int depth) {
            this.url = url;
            this.depth = depth;
        }
    }

    /**
     * Inner class for URL status
     */
    private static class URLStatus {
        int statusCode;
    }

    /**
     * Inner class for broken link information
     */
    public static class BrokenLink {
        public final String url;
        public final int statusCode;
        public final String statusDescription;
        public final int depth;

        public BrokenLink(String url, int statusCode, String statusDescription, int depth) {
            this.url = url;
            this.statusCode = statusCode;
            this.statusDescription = statusDescription;
            this.depth = depth;
        }

        @Override
        public String toString() {
            return statusCode + " - " + url + " (depth: " + depth + ")";
        }
    }
}