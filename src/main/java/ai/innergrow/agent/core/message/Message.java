package ai.innergrow.agent.core.message;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Message passed between agents via MessageBus
 */
@Data
@Builder
public class Message {
    
    /**
     * Unique message ID
     */
    private String id;
    
    /**
     * Message type/topic
     */
    private MessageType type;
    
    /**
     * Source agent ID
     */
    private String from;
    
    /**
     * Target agent ID (null for broadcast)
     */
    private String to;
    
    /**
     * Message payload
     */
    private Object payload;
    
    /**
     * Conversation ID for context tracking
     */
    private String conversationId;
    
    /**
     * Timestamp
     */
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
    
    /**
     * Additional metadata
     */
    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();
}
