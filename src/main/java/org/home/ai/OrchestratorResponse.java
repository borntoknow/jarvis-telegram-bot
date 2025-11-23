package org.home.ai;

import java.util.Map;

/**
 * Response from the Orchestrator containing the selected model and tool
 * results.
 */
public class OrchestratorResponse {
    private final String selectedModel;
    private final Map<String, String> toolResults;
    private final String reasoning;

    public OrchestratorResponse(String selectedModel, Map<String, String> toolResults, String reasoning) {
        this.selectedModel = selectedModel;
        this.toolResults = toolResults;
        this.reasoning = reasoning;
    }

    public String getSelectedModel() {
        return selectedModel;
    }

    public Map<String, String> getToolResults() {
        return toolResults;
    }

    public String getReasoning() {
        return reasoning;
    }

    /**
     * Build enriched context from tool results
     */
    public String buildToolContext() {
        if (toolResults.isEmpty()) {
            return "";
        }

        StringBuilder context = new StringBuilder("\n\n**System Tools Executed:**\n");
        for (Map.Entry<String, String> entry : toolResults.entrySet()) {
            context.append("- ").append(entry.getKey()).append(": ").append(entry.getValue()).append("\n");
        }
        return context.toString();
    }

    @Override
    public String toString() {
        return "OrchestratorResponse{" +
                "selectedModel='" + selectedModel + '\'' +
                ", toolResults=" + toolResults +
                ", reasoning='" + reasoning + '\'' +
                '}';
    }
}
