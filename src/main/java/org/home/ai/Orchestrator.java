package org.home.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.home.tools.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * AI Orchestrator that analyzes user requests and determines:
 * - Which tools to use (time, weather, calculator, etc.)
 * - Which specialized model is best (vision, code, math, general)
 */
public class Orchestrator {
    private static final Logger logger = LoggerFactory.getLogger(Orchestrator.class);

    private final OpenRouterClient client;
    private final ModelSelector modelSelector;
    private final Map<String, Tool> tools;

    // Orchestrator model - fast and good at following instructions
    private static final String ORCHESTRATOR_MODEL = "meta-llama/llama-3.3-70b-instruct:free";

    public Orchestrator(OpenRouterClient client, ModelSelector modelSelector) {
        this.client = client;
        this.modelSelector = modelSelector;
        this.tools = new HashMap<>();

        logger.info("Orchestrator initialized");
    }

    /**
     * Register a tool for use by the orchestrator
     */
    public void registerTool(Tool tool) {
        tools.put(tool.getName(), tool);
        logger.info("Registered tool: {} - {}", tool.getName(), tool.getDescription());
    }

    /**
     * Analyze a user request and determine the best approach
     */
    public OrchestratorResponse analyze(String userMessage, boolean hasImage) {
        logger.info("Analyzing request (hasImage={}): {}", hasImage,
                userMessage.length() > 100 ? userMessage.substring(0, 100) + "..." : userMessage);

        try {
            // 1. Get AI analysis
            OrchestratorDecision decision = getAIDecision(userMessage, hasImage);
            logger.info("Orchestrator decision: {}", decision);

            // 2. Execute tools
            Map<String, String> toolResults = new HashMap<>();
            for (String toolName : decision.getTools()) {
                Tool tool = tools.get(toolName);
                if (tool != null) {
                    try {
                        String result = tool.execute(null);
                        toolResults.put(toolName, result);
                        logger.info("Tool {} executed: {}", toolName, result);
                    } catch (Exception e) {
                        logger.error("Tool {} failed", toolName, e);
                        toolResults.put(toolName, "Error: " + e.getMessage());
                    }
                } else {
                    logger.warn("Tool {} not found", toolName);
                }
            }

            // 3. Select specialized model
            String selectedModel = selectModel(decision.getModelType(), hasImage);
            logger.info("Selected model: {}", selectedModel);

            return new OrchestratorResponse(selectedModel, toolResults, decision.getReasoning());

        } catch (Exception e) {
            logger.error("Orchestrator analysis failed", e);
            // Fallback to default behavior
            String fallbackModel = hasImage ? modelSelector.getBestVisionModel() : modelSelector.getBestModel();
            return new OrchestratorResponse(fallbackModel, Collections.emptyMap(),
                    "Orchestrator failed, using fallback");
        }
    }

    /**
     * Use AI to analyze the request and determine tools/model
     */
    private OrchestratorDecision getAIDecision(String userMessage, boolean hasImage) throws Exception {
        String analysisPrompt = buildAnalysisPrompt(userMessage, hasImage);

        // Build message array for orchestrator
        JsonArray messages = new JsonArray();

        // User message
        JsonObject userMsg = new JsonObject();
        userMsg.addProperty("role", "user");
        userMsg.addProperty("content", analysisPrompt);
        messages.add(userMsg);

        // Call AI using getChatResponse (includes system prompt)
        String systemPrompt = "You are an AI orchestrator. Analyze requests and respond ONLY with valid JSON.";
        String response = client.getChatResponse(messages, systemPrompt, ORCHESTRATOR_MODEL);

        // Parse JSON response
        return parseDecision(response);
    }

    /**
     * Build the analysis prompt for the orchestrator
     */
    private String buildAnalysisPrompt(String userMessage, boolean hasImage) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Analyze this user request and determine:\n");
        prompt.append("1. What tools are needed (available: ");
        prompt.append(String.join(", ", tools.keySet()));
        prompt.append(")\n");
        prompt.append("2. What type of model is best:\n");
        prompt.append("   - vision: for image analysis\n");
        prompt.append("   - code: for programming questions\n");
        prompt.append("   - math: for calculations and math problems\n");
        prompt.append("   - general: for everything else\n\n");

        if (hasImage) {
            prompt.append("NOTE: User sent an image, so vision model is likely needed.\n\n");
        }

        prompt.append("User request: \"").append(userMessage).append("\"\n\n");
        prompt.append("Respond ONLY with valid JSON in this exact format:\n");
        prompt.append("{\n");
        prompt.append("  \"tools\": [\"time\"],\n");
        prompt.append("  \"model_type\": \"general\",\n");
        prompt.append("  \"reasoning\": \"brief explanation\"\n");
        prompt.append("}\n");

        return prompt.toString();
    }

    /**
     * Parse the AI's JSON decision
     */
    private OrchestratorDecision parseDecision(String response) {
        try {
            // Extract JSON from response (might have extra text)
            int jsonStart = response.indexOf('{');
            int jsonEnd = response.lastIndexOf('}') + 1;

            if (jsonStart == -1 || jsonEnd <= jsonStart) {
                throw new Exception("No JSON found in response");
            }

            String jsonStr = response.substring(jsonStart, jsonEnd);
            JsonObject json = JsonParser.parseString(jsonStr).getAsJsonObject();

            // Extract tools array
            List<String> toolsList = new ArrayList<>();
            if (json.has("tools") && json.get("tools").isJsonArray()) {
                json.getAsJsonArray("tools").forEach(el -> toolsList.add(el.getAsString()));
            }

            String modelType = json.has("model_type") ? json.get("model_type").getAsString() : "general";

            String reasoning = json.has("reasoning") ? json.get("reasoning").getAsString() : "No reasoning provided";

            return new OrchestratorDecision(toolsList, modelType, reasoning);

        } catch (Exception e) {
            logger.error("Failed to parse decision: {}", response, e);
            // Return safe defaults
            return new OrchestratorDecision(
                    Collections.emptyList(),
                    "general",
                    "Failed to parse AI response");
        }
    }

    /**
     * Select the appropriate specialized model based on type
     */
    private String selectModel(String modelType, boolean hasImage) {
        // Vision takes priority if image is present
        if (hasImage || "vision".equals(modelType)) {
            return modelSelector.getBestVisionModel();
        }

        // For other types, we'll use model selector's best model for now
        // In future, can add specialized methods for code/math models
        switch (modelType) {
            case "code":
                // Future: modelSelector.getBestCodeModel()
                return "qwen/qwen-2.5-coder-32b-instruct:free";
            case "math":
                // Future: modelSelector.getBestMathModel()
                return "qwen/qwen-2.5-72b-instruct:free";
            case "general":
            default:
                return modelSelector.getBestModel();
        }
    }
}
