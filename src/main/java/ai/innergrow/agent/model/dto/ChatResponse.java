package ai.innergrow.agent.model.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Agent response to user
 */
@Data
@Builder
public class ChatResponse {
    
    /**
     * Response message
     */
    private String message;
    
    /**
     * Conversation ID
     */
    private String conversationId;
    
    /**
     * Agents that contributed to this response
     */
    @Builder.Default
    private List<String> involvedAgents = new ArrayList<>();
    
    /**
     * Tools that were used
     */
    @Builder.Default
    private List<String> usedTools = new ArrayList<>();
    
    /**
     * Sources/references (for knowledge-based answers)
     */
    @Builder.Default
    private List<String> sources = new ArrayList<>();
    
    /**
     * Response timestamp
     */
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
    
    /**
     * Execution time in milliseconds
     */
    private Long executionTimeMs;
    
    /**
     * Additional metadata
     */
    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();
}
