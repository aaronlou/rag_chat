package ai.innergrow.agent.core.tool;

import java.util.Map;

/**
 * Base interface for all tools in the system
 * Tools are actions that agents can invoke
 */
public interface Tool {
    
    /**
     * Get the unique name of this tool
     */
    String getName();
    
    /**
     * Get the description of what this tool does
     */
    String getDescription();
    
    /**
     * Get the parameter schema for this tool
     */
    Map<String, ToolParameter> getParameters();
    
    /**
     * Execute the tool with given parameters
     * @param parameters Input parameters
     * @return Tool execution result
     */
    ToolResult execute(Map<String, Object> parameters);
    
    /**
     * Validate parameters before execution
     */
    default boolean validateParameters(Map<String, Object> parameters) {
        Map<String, ToolParameter> schema = getParameters();
        
        // Check all required parameters are present
        for (Map.Entry<String, ToolParameter> entry : schema.entrySet()) {
            if (entry.getValue().isRequired() && !parameters.containsKey(entry.getKey())) {
                return false;
            }
        }
        
        return true;
    }
}
