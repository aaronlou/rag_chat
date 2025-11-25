package ai.innergrow.agent.core.memory;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * A single memory entry
 */
@Data
@Builder
public class MemoryEntry {
    
    /**
     * Unique ID
     */
    private String id;
    
    /**
     * Conversation ID
     */
    private String conversationId;
    
    /**
     * Memory content/message
     */
    private String content;
    
    /**
     * Role (user/assistant/system)
     */
    private String role;
    
    /**
     * Timestamp
     */
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
    
    /**
     * Relevance score (for search results)
     */
    private Double score;
    
    /**
     * Additional metadata
     */
    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();
}
