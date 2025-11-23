package org.home.tools;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Tool that provides current date and time information.
 */
public class TimeTool implements Tool {
    private static final Logger logger = LoggerFactory.getLogger(TimeTool.class);
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss EEEE");

    @Override
    public String getName() {
        return "time";
    }

    @Override
    public String getDescription() {
        return "Provides current date and time in local timezone";
    }

    @Override
    public String execute(String input) {
        try {
            LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Yekaterinburg"));
            String formatted = now.format(FORMATTER);
            logger.debug("TimeTool executed: {}", formatted);
            return formatted;
        } catch (Exception e) {
            logger.error("Failed to get current time", e);
            throw new RuntimeException("Failed to get current time", e);
        }
    }
}
