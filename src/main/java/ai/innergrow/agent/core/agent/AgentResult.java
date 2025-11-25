package ai.innergrow.agent.core.agent;

import lombok.Builder;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * Result returned by an agent after execution
 */
@Data
@Builder
public class AgentResult {
    
    /**
     * Whether the execution was successful
     */
    private boolean success;
    
    /**
     * The main result data
     */
    private Object data;
    
    /**
     * Error message if failed
     */
    private String error;
    
    /**
     * Agent that produced this result
     */
    private String agentId;
    
    /**
     * Next agent to invoke (for workflow control)
     */
    private String nextAgent;
    
    /**
     * Additional metadata
     */
    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();
    
    /**
     * Static factory method for success result
     */
    public static AgentResult success(String agentId, Object data) {
        return AgentResult.builder()
                .success(true)
                .agentId(agentId)
                .data(data)
                .build();
    }
    
    /**
     * Static factory method for failure result
     */
    public static AgentResult failure(String agentId, String error) {
        return AgentResult.builder()
                .success(false)
                .agentId(agentId)
                .error(error)
                .build();
    }
}
