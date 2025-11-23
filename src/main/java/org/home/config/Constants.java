package org.home.config;

/**
 * Application-wide constants.
 */
public class Constants {

    // API URLs
    public static final String TELEGRAM_API_BASE = "https://api.telegram.org/bot";
    public static final String OPENROUTER_API_URL = "https://openrouter.ai/api/v1/chat/completions";
    public static final String OPENROUTER_MODELS_URL = "https://openrouter.ai/api/v1/models";

    // URL Regex Pattern
    public static final String URL_REGEX = "((https?://)?([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}(/\\S*)?)";

    // HTTP Headers
    public static final String HTTP_REFERER = "https://github.com/borntoknow/telegramBotHome";
    public static final String HTTP_TITLE = "Jarvis Telegram Bot";

    // Command Keywords
    public static final String COMMAND_KEYWORD = "jv";
    public static final String MODELS_COMMAND = "/models";

    // Message Templates
    public static final String READING_LINK_TEMPLATE = "Reading link: %s ...";
    public static final String IMAGE_DESCRIPTION_DEFAULT = "Describe this image";

    // Image Processing
    public static final String IMAGE_BASE64_PREFIX = "data:image/jpeg;base64,";

    private Constants() {
        // Private constructor to prevent instantiation
    }
}
