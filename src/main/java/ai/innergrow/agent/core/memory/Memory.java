package ai.innergrow.agent.core.memory;

import java.util.List;
import java.util.Optional;

/**
 * Base interface for memory systems
 * Manages conversation context and knowledge retrieval
 */
public interface Memory {
    
    /**
     * Store a memory entry
     */
    void store(String key, Object value);
    
    /**
     * Retrieve a memory entry
     */
    Optional<Object> retrieve(String key);
    
    /**
     * Search memory by query
     */
    List<MemoryEntry> search(String query, int limit);
    
    /**
     * Clear memory for a conversation
     */
    void clear(String conversationId);
    
    /**
     * Get conversation history
     */
    List<MemoryEntry> getHistory(String conversationId, int limit);
}
