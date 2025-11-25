package ai.innergrow.agent.core.tool;

import lombok.Builder;
import lombok.Data;

/**
 * Describes a parameter for a tool
 */
@Data
@Builder
public class ToolParameter {
    
    /**
     * Parameter name
     */
    private String name;
    
    /**
     * Parameter description
     */
    private String description;
    
    /**
     * Data type (string, number, boolean, object, array)
     */
    private String type;
    
    /**
     * Whether this parameter is required
     */
    @Builder.Default
    private boolean required = false;
    
    /**
     * Default value if not provided
     */
    private Object defaultValue;
    
    /**
     * Example value
     */
    private Object example;
}
