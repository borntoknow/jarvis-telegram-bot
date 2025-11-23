package org.home.ai;

import java.util.List;
import java.util.Map;

/**
 * Represents a decision made by the Orchestrator about how to handle a request.
 */
public class OrchestratorDecision {
    private final List<String> tools;
    private final String modelType;
    private final String reasoning;

    public OrchestratorDecision(List<String> tools, String modelType, String reasoning) {
        this.tools = tools;
        this.modelType = modelType;
        this.reasoning = reasoning;
    }

    public List<String> getTools() {
        return tools;
    }

    public String getModelType() {
        return modelType;
    }

    public String getReasoning() {
        return reasoning;
    }

    @Override
    public String toString() {
        return "OrchestratorDecision{" +
                "tools=" + tools +
                ", modelType='" + modelType + '\'' +
                ", reasoning='" + reasoning + '\'' +
                '}';
    }
}
