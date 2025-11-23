package org.home.tools;

/**
 * Interface for tools that can be used by the AI Orchestrator.
 * Tools provide specific functionality like time, weather, calculations, etc.
 */
public interface Tool {
    /**
     * Get the unique name of this tool
     * 
     * @return tool name (e.g., "time", "weather", "calculator")
     */
    String getName();

    /**
     * Get a description of what this tool does
     * 
     * @return human-readable description for the orchestrator
     */
    String getDescription();

    /**
     * Execute the tool with optional input
     * 
     * @param input optional input for the tool (can be null)
     * @return result as a string
     * @throws Exception if tool execution fails
     */
    String execute(String input) throws Exception;
}
