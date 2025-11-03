package com.automation;

import org.w3c.dom.Document;

import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;

import javax.xml.parsers.DocumentBuilderFactory;

import java.io.File;

import java.io.InputStream;

import java.net.HttpURLConnection;

import java.net.URL;

import java.util.ArrayList;

import java.util.List;

public class SitemapUtils {

    /**

     * Extracts all URLs from a given XML sitemap

     * @param sitemapUrl The URL of the sitemap to parse

     * @return List of URLs found in the sitemap

     */

    public static List<String> extractUrlsFromSitemap(String sitemapUrl) {

        List<String> urls = new ArrayList<>();

        try {

            URL url = new URL(sitemapUrl);

            HttpURLConnection connection = (HttpURLConnection) url.openConnection();

            connection.setRequestMethod("GET");

            connection.setConnectTimeout(15000);

            connection.setReadTimeout(15000);

            connection.setRequestProperty("User-Agent",

                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Enhanced Site Audit Suite v2.2");

            InputStream inputStream = connection.getInputStream();

            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();

            DocumentBuilder builder = factory.newDocumentBuilder();

            Document doc = builder.parse(inputStream);

            inputStream.close();

            NodeList nodeList = doc.getElementsByTagName("loc");

            for (int i = 0; i < nodeList.getLength(); i++) {

                String urlText = nodeList.item(i).getTextContent().trim();

                if (!urlText.isEmpty() && isValidUrl(urlText)) {

                    urls.add(urlText);

                }

            }

            System.out.println("📄 Found " + urls.size() + " valid URLs in sitemap: " + sitemapUrl);

        } catch (Exception e) {

            System.err.println("❌ Error parsing sitemap " + sitemapUrl + ": " + e.getMessage());

        }

        return urls;

    }

    /**

     * Extracts the base domain from a URL

     * @param urlString The URL to extract domain from

     * @return Base domain (e.g., "example.com")

     */

    public static String extractDomain(String urlString) {

        try {

            URL url = new URL(urlString);

            String host = url.getHost();

// Remove www. if present

            if (host.startsWith("www.")) {

                host = host.substring(4);

            }

            return host.toLowerCase();

        } catch (Exception e) {

            return null;

        }

    }

    /**

     * Determines if a URL is external to a given domain

     * @param urlToCheck The URL to check

     * @param baseDomain The base domain to compare against

     * @return true if URL is external

     */

    public static boolean isExternalUrl(String urlToCheck, String baseDomain) {

        try {

            String checkDomain = extractDomain(urlToCheck);

            String compareDomain = extractDomain(baseDomain);

            return checkDomain != null && compareDomain != null && !checkDomain.equals(compareDomain);

        } catch (Exception e) {

            return true; // Assume external if we can't determine

        }

    }

    /**

     * Creates a directory if it doesn't exist

     * @param dirPath Path to the directory

     */

    public static void ensureDirectory(String dirPath) {

        File dir = new File(dirPath);

        if (!dir.exists()) {

            if (dir.mkdirs()) {

                System.out.println("📁 Created directory: " + dirPath);

            }

        }

    }

    /**

     * Creates the outputs directory if it doesn't exist

     */

    public static void ensureOutputsDirectory() {

        ensureDirectory("outputs");

    }

    /**

     * Creates the reports directory if it doesn't exist

     */

    public static void ensureReportsDirectory() {

        ensureDirectory("reports");

    }

    /**

     * Validates if a string is a valid URL

     * @param urlString The URL string to validate

     * @return true if valid, false otherwise

     */

    public static boolean isValidUrl(String urlString) {

        try {

            new URL(urlString);

// Filter out common non-page URLs

            String lower = urlString.toLowerCase();

            return !lower.matches(".*\\.(jpg|jpeg|png|gif|svg|webp|bmp|tiff|css|js|pdf|zip|doc|docx|xls|xlsx|mp3|mp4|avi)$") &&

                    !lower.contains("mailto:") &&

                    !lower.contains("tel:") &&

                    !lower.contains("javascript:") &&

                    !lower.contains("data:");

        } catch (Exception e) {

            return false;

        }

    }

    /**

     * Enhanced URL validation for link crawling

     * @param urlString The URL string to validate

     * @return true if valid for crawling, false otherwise

     */

    public static boolean isValidCrawlableUrl(String urlString) {

        if (!isValidUrl(urlString)) {

            return false;

        }

        String lower = urlString.toLowerCase();

// Additional filters for crawling

        return !lower.contains("#") || lower.indexOf("#") == lower.length() - 1; // Allow fragments at end only

    }

    /**

     * Truncates text to a specified length with ellipsis

     * @param text The text to truncate

     * @param maxLength Maximum length

     * @return Truncated text with ellipsis if needed

     */

    public static String truncateText(String text, int maxLength) {

        if (text == null) return "";

        if (text.length() <= maxLength) return text;

        return text.substring(0, maxLength - 3) + "...";

    }

    /**

     * Formats a number with commas for better readability

     * @param number The number to format

     * @return Formatted number string

     */

    public static String formatNumber(int number) {

        return String.format("%,d", number);

    }

    /**

     * Formats a number with commas for better readability (long version)

     * @param number The number to format

     * @return Formatted number string

     */

    public static String formatNumber(long number) {

        return String.format("%,d", number);

    }

    /**

     * Escapes HTML characters for safe display

     * @param text The text to escape

     * @return HTML-escaped text

     */

    public static String escapeHtml(String text) {

        if (text == null) return "";

        return text.replace("&", "&amp;")

                .replace("<", "&lt;")

                .replace(">", "&gt;")

                .replace("\"", "&quot;")

                .replace("'", "&#39;");

    }

    /**

     * Determines if an issue is considered critical for fail-only reporting

     * @param issueType The type of issue

     * @param severity The severity level

     * @return true if should be included in fail-only reports

     */

    public static boolean isFailureIssue(String issueType, String severity) {

        if (severity == null) return false;

// Include failures and warnings, exclude passes/info

        return severity.toLowerCase().contains("fail") ||

                severity.toLowerCase().contains("error") ||

                severity.toLowerCase().contains("warning") ||

                severity.toLowerCase().contains("critical");

    }

    /**

     * Generates a severity score for prioritizing issues

     * @param issueDescription Description of the issue

     * @return Severity score (higher = more critical)

     */

    public static int getSeverityScore(String issueDescription) {

        if (issueDescription == null) return 0;

        String lower = issueDescription.toLowerCase();

// Critical issues (score 100+)

        if (lower.contains("missing title") || lower.contains("404") ||

                lower.contains("500") || lower.contains("security")) {

            return 100;

        }

// High issues (score 75-99)

        if (lower.contains("missing meta") || lower.contains("missing h1") ||

                lower.contains("console error") || lower.contains("csp violation")) {

            return 85;

        }

// Medium issues (score 50-74)

        if (lower.contains("too long") || lower.contains("multiple h1") ||

                lower.contains("missing alt") || lower.contains("redirect")) {

            return 65;

        }

// Low issues (score 25-49)

        if (lower.contains("missing structured data") ||

                lower.contains("font consistency")) {

            return 35;

        }

        return 25; // Default for other issues

    }

    /**

     * Categorizes a URL based on its type

     * @param url The URL to categorize

     * @return URL category string

     */

    public static String categorizeUrl(String url) {

        if (url == null) return "UNKNOWN";

        String lower = url.toLowerCase();

        if (lower.contains("api.") || lower.contains("/api/")) {

            return "API_ENDPOINT";

        } else if (lower.matches(".*\\.(css|js)$")) {

            return "RESOURCE_FILE";

        } else if (lower.matches(".*\\.(jpg|jpeg|png|gif|svg|webp|bmp)$")) {

            return "IMAGE";

        } else if (lower.matches(".*\\.(pdf|doc|docx|xls|xlsx|zip)$")) {

            return "DOCUMENT";

        } else if (lower.contains("mailto:")) {

            return "EMAIL";

        } else if (lower.contains("tel:")) {

            return "PHONE";

        } else {

            return "WEBPAGE";

        }

    }

    /**

     * Cleans a URL by removing unnecessary parameters and fragments

     * @param url The URL to clean

     * @return Cleaned URL

     */

    public static String cleanUrl(String url) {

        if (url == null) return null;

        try {

// Remove common tracking parameters

            String cleaned = url.replaceAll("[?&](utm_[^&]*|gclid=[^&]*|fbclid=[^&]*)", "");

// Remove empty query string

            if (cleaned.endsWith("?")) {

                cleaned = cleaned.substring(0, cleaned.length() - 1);

            }

// Remove fragments (everything after #)

            if (cleaned.contains("#")) {

                cleaned = cleaned.substring(0, cleaned.indexOf("#"));

            }

            return cleaned;

        } catch (Exception e) {

            return url;

        }

    }

    /**

     * Extracts the protocol from a URL

     * @param url The URL to extract protocol from

     * @return Protocol (http, https, etc.) or null if invalid

     */

    public static String extractProtocol(String url) {

        try {

            URL urlObj = new URL(url);

            return urlObj.getProtocol();

        } catch (Exception e) {

            return null;

        }

    }

    /**

     * Checks if a URL uses secure protocol (HTTPS)

     * @param url The URL to check

     * @return true if HTTPS, false otherwise

     */

    public static boolean isSecureUrl(String url) {

        String protocol = extractProtocol(url);

        return "https".equalsIgnoreCase(protocol);

    }

}