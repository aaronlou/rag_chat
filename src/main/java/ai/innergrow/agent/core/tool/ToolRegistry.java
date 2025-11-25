package ai.innergrow.agent.core.tool;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry for managing all available tools
 * Tools can be registered/unregistered dynamically
 */
@Slf4j
@Component
public class ToolRegistry {
    
    private final Map<String, Tool> tools = new ConcurrentHashMap<>();
    
    /**
     * Register a tool
     */
    public void register(Tool tool) {
        String name = tool.getName();
        if (tools.containsKey(name)) {
            log.warn("Tool {} already registered, overwriting", name);
        }
        tools.put(name, tool);
        log.info("Registered tool: {} - {}", name, tool.getDescription());
    }
    
    /**
     * Unregister a tool
     */
    public void unregister(String toolName) {
        Tool removed = tools.remove(toolName);
        if (removed != null) {
            log.info("Unregistered tool: {}", toolName);
        }
    }
    
    /**
     * Get a tool by name
     */
    public Optional<Tool> getTool(String name) {
        return Optional.ofNullable(tools.get(name));
    }
    
    /**
     * Get all registered tools
     */
    public List<Tool> getAllTools() {
        return new ArrayList<>(tools.values());
    }
    
    /**
     * Get tool names
     */
    public Set<String> getToolNames() {
        return new HashSet<>(tools.keySet());
    }
    
    /**
     * Check if a tool exists
     */
    public boolean hasTool(String name) {
        return tools.containsKey(name);
    }
    
    /**
     * Get tools by category/tag (if implemented)
     */
    public List<Tool> getToolsByDescription(String keyword) {
        return tools.values().stream()
                .filter(tool -> tool.getDescription().toLowerCase()
                        .contains(keyword.toLowerCase()))
                .toList();
    }
}
