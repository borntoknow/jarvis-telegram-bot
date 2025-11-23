package org.home;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.home.ai.OpenRouterClient;
import org.home.ai.Orchestrator;
import org.home.ai.OrchestratorResponse;
import org.home.config.BotConfig;
import org.home.config.Constants;
import org.home.telegram.TelegramApiClient;
import org.home.tools.TimeTool;
import org.home.util.HistoryManager;
import org.home.util.ImageUtil;
import org.home.util.WebScraper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TelegramBot {

    private static final Logger logger = LoggerFactory.getLogger(TelegramBot.class);

    private final TelegramApiClient telegramApi;
    private final OpenRouterClient aiClient;
    private final Orchestrator orchestrator;
    private final HistoryManager historyManager;
    private final ImageUtil imageUtil;
    private final WebScraper webScraper;

    private long lastUpdateId = 0;
    private volatile boolean running = true;

    public TelegramBot() {
        this.telegramApi = new TelegramApiClient();
        this.aiClient = new OpenRouterClient();
        this.orchestrator = new Orchestrator(aiClient, aiClient.getModelSelector());
        this.historyManager = new HistoryManager(BotConfig.getMaxHistorySize());
        this.imageUtil = new ImageUtil(telegramApi.getClient());
        this.webScraper = new WebScraper();

        // Register tools
        orchestrator.registerTool(new TimeTool());
    }

    public void start() {
        logger.info("Starting Telegram Bot with manual polling...");
        setupCommands();
        while (running) {
            try {
                pollUpdates();
            } catch (Exception e) {
                logger.error("Error in polling loop: {}", e.getMessage(), e);
                try {
                    Thread.sleep(5000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    private void pollUpdates() {
        JsonArray updates = telegramApi.getUpdates(lastUpdateId);
        if (updates == null)
            return;

        for (JsonElement element : updates) {
            JsonObject update = element.getAsJsonObject();
            lastUpdateId = update.get("update_id").getAsLong();
            processUpdate(update);
        }
    }

    private void processUpdate(JsonObject update) {
        if (update.has("message")) {
            processStandardMessage(update.getAsJsonObject("message"));
        } else if (update.has("business_message")) {
            processBusinessMessage(update.getAsJsonObject("business_message"));
        }
    }

    private void processStandardMessage(JsonObject message) {
        if (!message.has("from"))
            return;

        long senderId = message.getAsJsonObject("from").get("id").getAsLong();
        if (senderId != BotConfig.getAllowedUserId()) {
            logger.info("Ignoring message from unauthorized user: {}", senderId);
            return;
        }

        long chatId = message.getAsJsonObject("chat").get("id").getAsLong();

        if (message.has("text")) {
            String text = message.get("text").getAsString();
            processTextMessage(chatId, text, null, null);
        } else if (message.has("photo")) {
            String caption = message.has("caption") ? message.get("caption").getAsString() : "";
            String fileId = imageUtil.getLargestPhotoFileId(message.getAsJsonArray("photo"));
            String base64Image = imageUtil.downloadPhotoAsBase64(fileId);
            processTextMessage(chatId, caption, base64Image, null);
        }
    }

    private void processBusinessMessage(JsonObject businessMessage) {
        if (!businessMessage.has("from"))
            return;

        long senderId = businessMessage.getAsJsonObject("from").get("id").getAsLong();
        long chatId = businessMessage.getAsJsonObject("chat").get("id").getAsLong();
        String businessConnectionId = businessMessage.get("business_connection_id").getAsString();

        String text = "";
        String base64Image = null;

        if (businessMessage.has("text")) {
            text = businessMessage.get("text").getAsString();
        } else if (businessMessage.has("photo")) {
            text = businessMessage.has("caption") ? businessMessage.get("caption").getAsString() : "";
            String fileId = imageUtil.getLargestPhotoFileId(businessMessage.getAsJsonArray("photo"));
            base64Image = imageUtil.downloadPhotoAsBase64(fileId);
        } else {
            return;
        }

        logger.info("Received BUSINESS message from chatId={} (sender={}): '{}' (Image: {})",
                chatId, senderId, text, base64Image != null);

        String firstName = businessMessage.getAsJsonObject("from").has("first_name")
                ? businessMessage.getAsJsonObject("from").get("first_name").getAsString()
                : "Unknown";
        String lastName = businessMessage.getAsJsonObject("from").has("last_name")
                ? " " + businessMessage.getAsJsonObject("from").get("last_name").getAsString()
                : "";
        String fullName = (firstName + lastName).trim();
        String senderLabel = (senderId == BotConfig.getAllowedUserId()) ? "Me" : fullName;

        processTextMessage(chatId, text, base64Image, new MessageContext(senderId, senderLabel, businessConnectionId));
    }

    private void processTextMessage(long chatId, String text, String base64Image, MessageContext context) {
        logger.info("Processing message from chatId={}: '{}' (Image: {})", chatId, text, base64Image != null);

        if (text != null && text.equals(Constants.MODELS_COMMAND)) {
            String modelsList = aiClient.getFreeModels();
            sendMessage(chatId, modelsList, context);
            return;
        }

        String textToStore = text != null ? text : "";
        boolean isCommand = textToStore.toLowerCase().contains(Constants.COMMAND_KEYWORD);
        Integer readingMessageId = null;

        if (isCommand) {
            logger.info("Keyword '{}' detected. Processing with AI.", Constants.COMMAND_KEYWORD);
            textToStore = textToStore.replaceAll("(?i)" + Constants.COMMAND_KEYWORD, "").trim();
        } else if (context == null) {
            logger.info("Message does not contain keyword '{}'. Ignoring but stored in history.",
                    Constants.COMMAND_KEYWORD);
        }

        String urlContent = "";
        if (base64Image == null) {
            Pattern pattern = Pattern.compile(Constants.URL_REGEX);
            Matcher matcher = pattern.matcher(textToStore);

            if (matcher.find()) {
                String url = matcher.group(0);
                if (!url.startsWith("http")) {
                    url = "https://" + url;
                }
                readingMessageId = sendMessage(chatId, String.format(Constants.READING_LINK_TEMPLATE, url), context);
                String scrapedData = webScraper.scrape(url);
                urlContent = "\n\n[System: The user provided a link. Here is the content:\n" + scrapedData + "\n]";
            }
        }

        String historyContent = (context != null ? context.senderLabel + ": " : "") + textToStore + urlContent
                + (base64Image != null ? " [Image Attached]" : "");
        historyManager.addToHistory(chatId, "user", historyContent);

        if (isCommand || (context != null && context.senderId == BotConfig.getAllowedUserId() && isCommand)) {
            JsonArray history = historyManager.getHistory(chatId);

            if (base64Image != null) {
                historyManager.removeLastMessage(chatId);
                JsonObject multimodalMsg = imageUtil.createMultimodalMessage(textToStore, base64Image);
                history.add(multimodalMsg);
            }

            // Use Orchestrator to analyze and select model
            logger.info("Using Orchestrator to analyze request");
            OrchestratorResponse orchResponse = orchestrator.analyze(textToStore, base64Image != null);
            logger.info("Orchestrator selected model: {}, tools executed: {}",
                    orchResponse.getSelectedModel(), orchResponse.getToolResults().keySet());

            // Add tool results to context if any
            String enrichedPrompt = BotConfig.getSystemPrompt();
            if (!orchResponse.getToolResults().isEmpty()) {
                enrichedPrompt += orchResponse.buildToolContext();
                logger.info("Enriched prompt with tool context");
            }

            // Get response using orchestrator-selected model
            String response = aiClient.getChatResponse(history, enrichedPrompt, orchResponse.getSelectedModel());

            historyManager.addToHistory(chatId, "assistant", response);

            if (readingMessageId != null) {
                telegramApi.editMessageText(chatId, readingMessageId, response,
                        context != null ? context.businessConnectionId : null);
            } else {
                sendMessage(chatId, response, context);
            }
        }
    }

    private Integer sendMessage(long chatId, String text, MessageContext context) {
        return telegramApi.sendMessage(chatId, text, context != null ? context.businessConnectionId : null);
    }

    private void setupCommands() {
        JsonObject command = new JsonObject();
        command.addProperty("command", "models");
        command.addProperty("description", "List available AI models");

        JsonArray commands = new JsonArray();
        commands.add(command);

        telegramApi.setMyCommands(commands);
    }

    private static class MessageContext {
        final long senderId;
        final String senderLabel;
        final String businessConnectionId;

        MessageContext(long senderId, String senderLabel, String businessConnectionId) {
            this.senderId = senderId;
            this.senderLabel = senderLabel;
            this.businessConnectionId = businessConnectionId;
        }
    }
}
