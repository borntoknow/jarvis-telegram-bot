package org.home.telegram;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import okhttp3.*;
import org.home.config.BotConfig;
import org.home.config.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Client for communicating with the Telegram Bot API.
 * Handles all HTTP operations for sending, editing, and deleting messages.
 */
public class TelegramApiClient {

    private static final Logger logger = LoggerFactory.getLogger(TelegramApiClient.class);
    private final String apiUrl;
    private final OkHttpClient client;
    private final Gson gson;

    public TelegramApiClient() {
        this.apiUrl = Constants.TELEGRAM_API_BASE + BotConfig.getBotToken();
        this.client = new OkHttpClient.Builder()
                .connectTimeout(BotConfig.getHttpConnectTimeout(), TimeUnit.SECONDS)
                .readTimeout(BotConfig.getHttpReadTimeout(), TimeUnit.SECONDS)
                .writeTimeout(BotConfig.getHttpWriteTimeout(), TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
    }

    /**
     * Polls Telegram for new updates.
     * 
     * @param offset The update offset to start from
     * @return JsonArray of updates, or null if failed
     */
    public JsonArray getUpdates(long offset) {
        String url = apiUrl + "/getUpdates?timeout=25&offset=" + (offset + 1);
        Request request = new Request.Builder().url(url).build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                logger.error("Failed to get updates: {}", response);
                return null;
            }

            String responseBody = response.body().string();
            JsonObject json = gson.fromJson(responseBody, JsonObject.class);

            if (!json.get("ok").getAsBoolean()) {
                logger.error("Telegram API error: {}", json);
                return null;
            }

            return json.getAsJsonArray("result");
        } catch (IOException e) {
            logger.error("Network error getting updates: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Sends a message to a chat.
     * 
     * @param chatId               Chat ID
     * @param text                 Message text
     * @param businessConnectionId Optional business connection ID
     * @return Message ID of sent message, or null if failed
     */
    public Integer sendMessage(long chatId, String text, String businessConnectionId) {
        JsonObject json = new JsonObject();
        json.addProperty("chat_id", chatId);
        json.addProperty("text", text);

        if (businessConnectionId != null) {
            json.addProperty("business_connection_id", businessConnectionId);
        }

        RequestBody body = RequestBody.create(json.toString(), MediaType.get("application/json"));
        Request request = new Request.Builder()
                .url(apiUrl + "/sendMessage")
                .post(body)
                .build();

        try (Response response = client.newCall(request).execute()) {
            String responseBody = response.body().string();
            if (!response.isSuccessful()) {
                logger.error("Failed to send message: {}", responseBody);
                return null;
            } else {
                logger.info("Sent message to chatId={} (business={}): '{}'", chatId, businessConnectionId, text);
                JsonObject jsonResponse = gson.fromJson(responseBody, JsonObject.class);
                return jsonResponse.getAsJsonObject("result").get("message_id").getAsInt();
            }
        } catch (IOException e) {
            logger.error("Network error sending message: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Edits the text of an existing message.
     * 
     * @param chatId               Chat ID
     * @param messageId            Message ID to edit
     * @param text                 New text
     * @param businessConnectionId Optional business connection ID
     */
    public void editMessageText(long chatId, int messageId, String text, String businessConnectionId) {
        JsonObject json = new JsonObject();
        json.addProperty("chat_id", chatId);
        json.addProperty("message_id", messageId);
        json.addProperty("text", text);

        if (businessConnectionId != null) {
            json.addProperty("business_connection_id", businessConnectionId);
        }

        RequestBody body = RequestBody.create(json.toString(), MediaType.get("application/json"));
        Request request = new Request.Builder()
                .url(apiUrl + "/editMessageText")
                .post(body)
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                logger.error("Failed to edit message: {}", response.body().string());
            } else {
                logger.info("Edited messageId={} in chatId={}", messageId, chatId);
            }
        } catch (IOException e) {
            logger.error("Network error editing message: {}", e.getMessage());
        }
    }

    /**
     * Deletes a message.
     * 
     * @param chatId    Chat ID
     * @param messageId Message ID to delete
     */
    public void deleteMessage(long chatId, int messageId) {
        JsonObject json = new JsonObject();
        json.addProperty("chat_id", chatId);
        json.addProperty("message_id", messageId);

        RequestBody body = RequestBody.create(json.toString(), MediaType.get("application/json"));
        Request request = new Request.Builder()
                .url(apiUrl + "/deleteMessage")
                .post(body)
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                logger.error("Failed to delete message: {}", response.body().string());
            } else {
                logger.info("Deleted messageId={} in chatId={}", messageId, chatId);
            }
        } catch (IOException e) {
            logger.error("Network error deleting message: {}", e.getMessage());
        }
    }

    /**
     * Sets bot commands.
     * 
     * @param commands JsonArray of command objects
     */
    public void setMyCommands(JsonArray commands) {
        JsonObject json = new JsonObject();
        json.add("commands", commands);

        RequestBody body = RequestBody.create(json.toString(), MediaType.get("application/json"));
        Request request = new Request.Builder()
                .url(apiUrl + "/setMyCommands")
                .post(body)
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                logger.error("Failed to set commands: {}", response.body().string());
            } else {
                logger.info("Bot commands set successfully.");
            }
        } catch (IOException e) {
            logger.error("Network error setting commands: {}", e.getMessage());
        }
    }

    public OkHttpClient getClient() {
        return client;
    }
}
