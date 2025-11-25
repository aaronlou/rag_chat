package ai.innergrow.agent.core.agent;

import lombok.Builder;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * Execution context passed between agents
 * Contains the current state, input, and shared data
 */
@Data
@Builder
public class AgentContext {

    /**
     * Unique conversation/session ID
     */
    private String conversationId;

    /**
     * User's input query
     */
    private String userQuery;

    /**
     * Current step in the workflow
     */
    private String currentStep;

    /**
     * Shared state between agents (key-value store)
     */
    @Builder.Default
    private Map<String, Object> state = new HashMap<>();

    /**
     * Conversation history
     */
    @Builder.Default
    private Map<String, Object> memory = new HashMap<>();

    /**
     * Additional metadata
     */
    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();

    /**
     * Helper method to set state
     */
    public void setState(String key, Object value) {
        this.state.put(key, value);
    }

    /**
     * Helper method to get state
     */
    public <T> T getState(String key) {
        return (T) this.state.get(key);
    }

    /**
     * Helper method to get state with type safety
     */
    public <T> T getState(String key, Class<T> type) {
        Object value = this.state.get(key);
        if (value != null && type.isInstance(value)) {
            return type.cast(value);
        }
        return null;
    }

    /**
     * Helper method to check if state exists
     */
    public boolean hasState(String key) {
        return this.state.containsKey(key);
    }
}
