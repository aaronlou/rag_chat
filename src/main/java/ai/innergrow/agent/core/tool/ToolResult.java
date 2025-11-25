package ai.innergrow.agent.core.tool;

import lombok.Builder;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * Result returned by a tool execution
 */
@Data
@Builder
public class ToolResult {
    
    /**
     * Whether the execution was successful
     */
    private boolean success;
    
    /**
     * The result data
     */
    private Object data;
    
    /**
     * Error message if failed
     */
    private String error;
    
    /**
     * Tool that produced this result
     */
    private String toolName;
    
    /**
     * Execution time in milliseconds
     */
    private long executionTimeMs;
    
    /**
     * Additional metadata
     */
    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();
    
    /**
     * Static factory for success
     */
    public static ToolResult success(String toolName, Object data) {
        return ToolResult.builder()
                .success(true)
                .toolName(toolName)
                .data(data)
                .build();
    }
    
    /**
     * Static factory for failure
     */
    public static ToolResult failure(String toolName, String error) {
        return ToolResult.builder()
                .success(false)
                .toolName(toolName)
                .error(error)
                .build();
    }
}
