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
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public class ModelSelector {
    private static final Logger logger = LoggerFactory.getLogger(ModelSelector.class);

    private final String apiKey;
    private final OkHttpClient client;
    private final Gson gson;

    private String currentBestModel = BotConfig.getFallbackModel();
    private long lastHealthCheckTime = 0;
    private final long checkIntervalMs = BotConfig.getModelCacheDurationMinutes() * 60 * 1000;

    private static final List<String> HIGH_TIER_KEYWORDS = Arrays.asList(
            "gemini-2.0-flash-exp", "gemini-exp-1206", "llama-3.3-70b",
            "qwen-2.5-72b", "llama-3.1-405b", "mistral-large");

    private static final List<String> MID_TIER_KEYWORDS = Arrays.asList(
            "llama-3.1-70b", "qwen-2.5-32b", "mistral-small", "gemma-2-27b");

    private static final List<String> VISION_MODEL_KEYWORDS = Arrays.asList(
            "gemini-2.0-flash-exp", "gemini-exp-1206", "gemini-flash-1.5",
            "llama-3.2-11b-vision", "llama-3.2-90b-vision", "llama-vision",
            "qwen-2-vl", "qwen-2.5-vl", "qwen2-vl", "qwen-vl",
            "pixtral", "12b-vision", "vision", "phi-3.5-vision");

    public ModelSelector(String apiKey) {
        this.apiKey = apiKey;
        this.client = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
    }

    public synchronized String getBestModel() {
        if (System.currentTimeMillis() - lastHealthCheckTime > checkIntervalMs) {
            logger.info("Model cache expired. Refreshing best model...");
            refreshBestModel();
        }
        return currentBestModel;
    }

    public synchronized String getBestVisionModel() {
        try {
            List<String> freeModels = fetchFreeModels();
            logger.info("Total free models available: {}", freeModels.size());

            List<String> visionModels = filterVisionModels(freeModels);
            logger.info("Found {} vision models total", visionModels.size());

            if (visionModels.isEmpty()) {
                logger.warn("No vision models found. Using fallback.");
                return BotConfig.getFallbackModel();
            }

            List<String> rankedModels = rankModels(visionModels);
            logger.info("Top 5 vision candidates: {}", rankedModels.stream().limit(5).collect(Collectors.toList()));

            List<String> candidates = rankedModels.stream().limit(5).collect(Collectors.toList());
            String bestCandidate = findFastestHealthyModel(candidates);

            if (bestCandidate != null) {
                logger.info("Selected vision model: {}", bestCandidate);
                return bestCandidate;
            } else {
                logger.warn("All vision candidates failed. Using fallback.");
                return BotConfig.getFallbackModel();
            }
        } catch (Exception e) {
            logger.error("Failed to get vision model", e);
            return BotConfig.getFallbackModel();
        }
    }

    public void forceRefresh() {
        refreshBestModel();
    }

    private void refreshBestModel() {
        try {
            List<String> freeModels = fetchFreeModels();
            if (freeModels.isEmpty()) {
                logger.warn("No free models found. Keeping current: {}", currentBestModel);
                return;
            }

            List<String> rankedModels = rankModels(freeModels);
            List<String> candidates = rankedModels.stream().limit(3).collect(Collectors.toList());
            String bestCandidate = findFastestHealthyModel(candidates);

            if (bestCandidate != null) {
                this.currentBestModel = bestCandidate;
                this.lastHealthCheckTime = System.currentTimeMillis();
                logger.info("Selected new best model: {}", currentBestModel);
            } else {
                logger.warn("All top candidates failed health check. Keeping current: {}", currentBestModel);
            }
        } catch (Exception e) {
            logger.error("Failed to refresh best model", e);
        }
    }

    private List<String> filterVisionModels(List<String> models) {
        return models.stream().filter(this::isVisionModel).collect(Collectors.toList());
    }

    private boolean isVisionModel(String modelId) {
        String lowerModelId = modelId.toLowerCase();
        for (String keyword : VISION_MODEL_KEYWORDS) {
            if (lowerModelId.contains(keyword.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    private List<String> fetchFreeModels() throws IOException {
        Request request = new Request.Builder()
                .url(Constants.OPENROUTER_MODELS_URL)
                .get()
                .addHeader("Authorization", "Bearer " + apiKey)
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful())
                throw new IOException("Unexpected code " + response);

            String responseBody = response.body().string();
            JsonObject json = gson.fromJson(responseBody, JsonObject.class);
            JsonArray data = json.getAsJsonArray("data");

            List<String> freeModels = new ArrayList<>();
            for (JsonElement element : data) {
                String id = element.getAsJsonObject().get("id").getAsString();
                if (id.endsWith(":free")) {
                    freeModels.add(id);
                }
            }
            return freeModels;
        }
    }

    private List<String> rankModels(List<String> models) {
        models.sort((m1, m2) -> {
            int score1 = getModelScore(m1);
            int score2 = getModelScore(m2);
            return Integer.compare(score2, score1);
        });
        return models;
    }

    private int getModelScore(String modelId) {
        for (String keyword : HIGH_TIER_KEYWORDS) {
            if (modelId.contains(keyword))
                return 100;
        }
        for (String keyword : MID_TIER_KEYWORDS) {
            if (modelId.contains(keyword))
                return 50;
        }
        return 10;
    }

    private String findFastestHealthyModel(List<String> candidates) {
        long bestLatency = Long.MAX_VALUE;
        String bestModel = null;

        for (String model : candidates) {
            long latency = checkModelLatency(model);
            if (latency != -1) {
                logger.info("Model {} is healthy. Latency: {}ms", model, latency);
                if (latency < bestLatency) {
                    bestLatency = latency;
                    bestModel = model;
                }
            } else {
                logger.warn("Model {} is unhealthy or unreachable.", model);
            }
        }
        return bestModel;
    }

    private long checkModelLatency(String modelId) {
        long start = System.currentTimeMillis();

        JsonObject json = new JsonObject();
        json.addProperty("model", modelId);
        JsonArray messages = new JsonArray();
        JsonObject msg = new JsonObject();
        msg.addProperty("role", "user");
        msg.addProperty("content", "hi");
        messages.add(msg);
        json.add("messages", messages);
        json.addProperty("max_tokens", 1);

        RequestBody body = RequestBody.create(json.toString(), MediaType.get("application/json"));
        Request request = new Request.Builder()
                .url(Constants.OPENROUTER_API_URL)
                .post(body)
                .addHeader("Authorization", "Bearer " + apiKey)
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (response.isSuccessful()) {
                return System.currentTimeMillis() - start;
            }
        } catch (Exception e) {
            // Ignore
        }
        return -1;
    }
}
