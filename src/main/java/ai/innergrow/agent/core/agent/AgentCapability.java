package ai.innergrow.agent.core.agent;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Describes what an agent can do
 */
@Data
@Builder
public class AgentCapability {
    
    /**
     * Agent name (unique identifier)
     */
    private String name;
    
    /**
     * Human-readable description of what this agent does
     */
    private String description;
    
    /**
     * List of capabilities/skills this agent has
     */
    private List<String> skills;
    
    /**
     * Input message types this agent accepts
     */
    private Class<?> inputType;
    
    /**
     * Output message types this agent produces
     */
    private Class<?> outputType;
    
    /**
     * Priority level (higher = more priority in routing)
     */
    @Builder.Default
    private int priority = 0;
}
