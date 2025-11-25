package ai.innergrow.agent.core.message;

/**
 * Types of messages in the multi-agent system
 */
public enum MessageType {
    
    // User interaction
    USER_QUERY,
    AGENT_RESPONSE,
    
    // Agent coordination
    TASK_REQUEST,
    TASK_RESULT,
    
    // Knowledge operations
    KNOWLEDGE_QUERY,
    KNOWLEDGE_RESULT,
    
    // Tool operations
    TOOL_CALL,
    TOOL_RESULT,
    
    // Memory operations
    MEMORY_STORE,
    MEMORY_RETRIEVE,
    
    // System events
    AGENT_STARTED,
    AGENT_COMPLETED,
    AGENT_FAILED,
    
    // Routing
    ROUTE_REQUEST,
    ROUTE_DECISION
}
