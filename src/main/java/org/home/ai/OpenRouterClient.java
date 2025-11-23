package org.home.ai;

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

public class OpenRouterClient {

    private static final Logger logger = LoggerFactory.getLogger(OpenRouterClient.class);
    private final String apiKey;
    private final OkHttpClient client;
    private final Gson gson;
    private final ModelSelector modelSelector;

    public OpenRouterClient() {
        this.apiKey = BotConfig.getOpenRouterApiKey();
        this.client = new OkHttpClient.Builder()
                .connectTimeout(BotConfig.getHttpConnectTimeout(), TimeUnit.SECONDS)
                .readTimeout(BotConfig.getHttpReadTimeout(), TimeUnit.SECONDS)
                .writeTimeout(BotConfig.getHttpWriteTimeout(), TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
        this.modelSelector = new ModelSelector(apiKey);
        logger.info("OpenRouter Client initialized successfully.");
    }

    public ModelSelector getModelSelector() {
        return modelSelector;
    }

    public String getResponse(String prompt) {
        try {
            JsonArray messages = new JsonArray();
            JsonObject systemMessage = new JsonObject();
            systemMessage.addProperty("role", "system");
            systemMessage.addProperty("content", "You are a helpful assistant.");
            messages.add(systemMessage);

            JsonObject userMessage = new JsonObject();
            userMessage.addProperty("role", "user");
            userMessage.addProperty("content", prompt);
            messages.add(userMessage);

            return sendRequest(messages, null);
        } catch (Exception e) {
            logger.error("Error getting response from OpenRouter", e);
            return "Sorry, I encountered an error communicating with the AI.";
        }
    }

    public String getChatResponse(JsonArray history, String systemPrompt) {
        return getChatResponse(history, systemPrompt, null);
    }

    public String getChatResponse(JsonArray history, String systemPrompt, String preferredModel) {
        try {
            JsonArray messages = new JsonArray();
            JsonObject systemMessage = new JsonObject();
            systemMessage.addProperty("role", "system");
            systemMessage.addProperty("content", systemPrompt);
            messages.add(systemMessage);

            messages.addAll(history);

            return sendRequest(messages, preferredModel);
        } catch (Exception e) {
            logger.error("Error getting response from OpenRouter", e);
            return "Sorry, I encountered an error communicating with the AI.";
        }
    }

    public String getFreeModels() {
        Request request = new Request.Builder()
                .url(Constants.OPENROUTER_MODELS_URL)
                .get()
                .addHeader("Authorization", "Bearer " + apiKey)
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                logger.error("Failed to fetch models: {}", response);
                return "Sorry, I couldn't fetch the list of models.";
            }

            String responseBody = response.body().string();
            JsonObject json = gson.fromJson(responseBody, JsonObject.class);
            JsonArray data = json.getAsJsonArray("data");

            StringBuilder sb = new StringBuilder("Available Free Models:\n\n");
            int count = 0;
            for (JsonElement element : data) {
                JsonObject model = element.getAsJsonObject();
                String id = model.get("id").getAsString();
                if (id.endsWith(":free")) {
                    String name = model.has("name") ? model.get("name").getAsString() : id;
                    sb.append("- ").append(name).append(" (`").append(id).append("`)\n");
                    count++;
                }
            }

            if (count == 0) {
                return "No free models found at the moment.";
            }

            return sb.toString();

        } catch (Exception e) {
            logger.error("Error fetching models", e);
            return "Sorry, I encountered an error fetching the models.";
        }
    }

    private String sendRequest(JsonArray messages, String preferredModel) throws IOException {
        logger.info("Sending request to OpenRouter with {} messages", messages.size());

        if (messages.size() > 0) {
            JsonElement lastMsgContent = messages.get(messages.size() - 1).getAsJsonObject().get("content");
            if (lastMsgContent.isJsonPrimitive()) {
                String lastMsg = lastMsgContent.getAsString();
                logger.info("Last message content preview: {}",
                        lastMsg.length() > 200 ? lastMsg.substring(0, 200) + "..." : lastMsg);
            } else {
                logger.info("Last message is multimodal (image + text).");
            }
        }

        String modelToUse = preferredModel != null ? preferredModel : modelSelector.getBestModel();
        logger.info("Using model: {}", modelToUse);

        String response = attemptRequest(messages, modelToUse);

        if (response == null && !modelToUse.equals(BotConfig.getFallbackModel())) {
            logger.warn("Primary model {} failed. Trying fallback: {}", modelToUse, BotConfig.getFallbackModel());
            response = attemptRequest(messages, BotConfig.getFallbackModel());

            if (response != null && preferredModel == null) {
                new Thread(() -> modelSelector.forceRefresh()).start();
            }
        }

        return response != null ? response : "Sorry, I couldn't get a response from any AI provider.";
    }

    private String attemptRequest(JsonArray messages, String model) {
        JsonObject requestBody = new JsonObject();
        requestBody.add("messages", messages);
        requestBody.addProperty("model", model);

        RequestBody body = RequestBody.create(
                gson.toJson(requestBody),
                MediaType.get("application/json; charset=utf-8"));

        Request request = new Request.Builder()
                .url(Constants.OPENROUTER_API_URL)
                .post(body)
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Content-Type", "application/json")
                .addHeader("HTTP-Referer", Constants.HTTP_REFERER)
                .addHeader("X-Title", Constants.HTTP_TITLE)
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String responseBody = response.body() != null ? response.body().string() : "null";
                logger.error("OpenRouter API request failed for model {}: code={}, body={}", model, response.code(),
                        responseBody);
                return null;
            }

            String responseBody = response.body().string();
            JsonObject jsonResponse = gson.fromJson(responseBody, JsonObject.class);

            if (jsonResponse.has("choices") && jsonResponse.getAsJsonArray("choices").size() > 0) {
                String content = jsonResponse.getAsJsonArray("choices")
                        .get(0).getAsJsonObject()
                        .getAsJsonObject("message")
                        .get("content").getAsString();

                String displayModelName = model.replace(":free", "");
                return content + "\n\n(Network: " + displayModelName + ")";
            } else {
                logger.warn("Unexpected response format from {}: {}", model, responseBody);
                return null;
            }
        } catch (Exception e) {
            logger.error("Error calling model {}: {}", model, e.getMessage());
            return null;
        }
    }
}
