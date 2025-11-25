package ai.innergrow.agent.model.dto;

import lombok.Builder;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * User chat request
 */
@Data
@Builder
public class ChatRequest {
    
    /**
     * User's query/message
     */
    private String query;
    
    /**
     * Conversation ID (null for new conversation)
     */
    private String conversationId;
    
    /**
     * User ID
     */
    private String userId;
    
    /**
     * Whether to stream the response
     */
    @Builder.Default
    private boolean stream = false;
    
    /**
     * Additional context/metadata
     */
    @Builder.Default
    private Map<String, Object> context = new HashMap<>();
}
