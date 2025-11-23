package org.home.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages chat history for conversations.
 * Maintains a rolling history with a maximum size per chat.
 */
public class HistoryManager {

    private static final Logger logger = LoggerFactory.getLogger(HistoryManager.class);
    private final Map<Long, LinkedList<JsonObject>> chatHistories = new ConcurrentHashMap<>();
    private final int maxHistorySize;

    public HistoryManager(int maxHistorySize) {
        this.maxHistorySize = maxHistorySize;
    }

    /**
     * Adds a message to the chat history.
     * 
     * @param chatId  Chat ID
     * @param role    Message role (user/assistant)
     * @param content Message content
     */
    public void addToHistory(long chatId, String role, String content) {
        chatHistories.putIfAbsent(chatId, new LinkedList<>());
        LinkedList<JsonObject> history = chatHistories.get(chatId);

        JsonObject message = new JsonObject();
        message.addProperty("role", role);
        message.addProperty("content", content);

        history.add(message);

        if (history.size() > maxHistorySize) {
            history.removeFirst();
        }
        logger.info("Added to history for chatId={}. Current size: {}", chatId, history.size());
    }

    /**
     * Retrieves the full chat history for a given chat.
     * 
     * @param chatId Chat ID
     * @return JsonArray containing the chat history
     */
    public JsonArray getHistory(long chatId) {
        JsonArray array = new JsonArray();
        if (chatHistories.containsKey(chatId)) {
            LinkedList<JsonObject> history = chatHistories.get(chatId);
            logger.info("Retrieving history for chatId={}. Size: {}", chatId, history.size());
            for (JsonObject msg : history) {
                array.add(msg);
            }
        } else {
            logger.info("No history found for chatId={}", chatId);
        }
        return array;
    }

    /**
     * Removes the last message from history for a given chat.
     * Useful when replacing a simple message with a multimodal one.
     * 
     * @param chatId Chat ID
     */
    public void removeLastMessage(long chatId) {
        if (chatHistories.containsKey(chatId)) {
            LinkedList<JsonObject> history = chatHistories.get(chatId);
            if (!history.isEmpty()) {
                history.removeLast();
                logger.info("Removed last message from history for chatId={}", chatId);
            }
        }
    }

    /**
     * Clears all history for a specific chat.
     * 
     * @param chatId Chat ID
     */
    public void clearHistory(long chatId) {
        chatHistories.remove(chatId);
        logger.info("Cleared history for chatId={}", chatId);
    }
}
