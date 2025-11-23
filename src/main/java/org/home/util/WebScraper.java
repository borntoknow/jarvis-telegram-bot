package org.home.util;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Web scraper for extracting content from URLs.
 */
public class WebScraper {

    private static final Logger logger = LoggerFactory.getLogger(WebScraper.class);

    public String scrape(String url) {
        logger.info("Scraping URL: {}", url);
        try {
            Document doc = Jsoup.connect(url).get();
            String title = doc.title();
            String body = doc.body().text();

            StringBuilder result = new StringBuilder();
            result.append("Page Title: ").append(title).append("\n\n");
            result.append("Page Content:\n");
            result.append(body.length() > 1000 ? body.substring(0, 1000) + "..." : body);

            return result.toString();
        } catch (Exception e) {
            logger.error("Error scraping URL: {}", url, e);
            return "Failed to scrape the page. Error: " + e.getMessage();
        }
    }
}
