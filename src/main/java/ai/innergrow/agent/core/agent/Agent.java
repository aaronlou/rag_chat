package ai.innergrow.agent.core.agent;

/**
 * Base interface for all agents in the multi-agent system.
 * Each agent should implement this interface to participate in the orchestration.
 */
public interface Agent {
    
    /**
     * Get the unique identifier of this agent
     */
    String getId();
    
    /**
     * Get the capability description of this agent
     */
    AgentCapability getCapability();
    
    /**
     * Execute the agent with given context
     * @param context The execution context containing input and state
     * @return The execution result
     */
    AgentResult execute(AgentContext context);
    
    /**
     * Check if this agent can handle the given context
     */
    boolean canHandle(AgentContext context);
}
