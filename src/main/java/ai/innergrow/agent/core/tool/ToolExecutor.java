package ai.innergrow.agent.core.tool;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Executes tools with safety measures:
 * - Parameter validation
 * - Timeout control
 * - Error handling
 * - Execution logging
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ToolExecutor {
    
    private final ToolRegistry toolRegistry;
    
    private static final long DEFAULT_TIMEOUT_SECONDS = 60;
    
    /**
     * Execute a tool synchronously
     */
    public ToolResult execute(String toolName, Map<String, Object> parameters) {
        long startTime = System.currentTimeMillis();
        
        try {
            // Get tool from registry
            Tool tool = toolRegistry.getTool(toolName)
                    .orElseThrow(() -> new IllegalArgumentException("Tool not found: " + toolName));
            
            // Validate parameters
            if (!tool.validateParameters(parameters)) {
                return ToolResult.failure(toolName, "Invalid parameters");
            }
            
            log.info("Executing tool: {} with parameters: {}", toolName, parameters);
            
            // Execute tool
            ToolResult result = tool.execute(parameters);
            
            // Set execution time
            long executionTime = System.currentTimeMillis() - startTime;
            result.setExecutionTimeMs(executionTime);
            
            log.info("Tool {} completed in {}ms with success: {}", 
                    toolName, executionTime, result.isSuccess());
            
            return result;
            
        } catch (Exception e) {
            log.error("Tool {} execution failed", toolName, e);
            return ToolResult.failure(toolName, e.getMessage());
        }
    }
    
    /**
     * Execute a tool asynchronously with timeout
     */
    public CompletableFuture<ToolResult> executeAsync(String toolName, Map<String, Object> parameters) {
        return executeAsync(toolName, parameters, DEFAULT_TIMEOUT_SECONDS);
    }
    
    /**
     * Execute a tool asynchronously with custom timeout
     */
    public CompletableFuture<ToolResult> executeAsync(String toolName, Map<String, Object> parameters, long timeoutSeconds) {
        return CompletableFuture.supplyAsync(() -> execute(toolName, parameters))
                .orTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .exceptionally(throwable -> {
                    log.error("Tool {} execution timeout or failed", toolName, throwable);
                    return ToolResult.failure(toolName, 
                            "Execution timeout or error: " + throwable.getMessage());
                });
    }
}
