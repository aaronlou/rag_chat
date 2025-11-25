package ai.innergrow.agent.tools.builtin;

import ai.innergrow.agent.core.tool.Tool;
import ai.innergrow.agent.core.tool.ToolParameter;
import ai.innergrow.agent.core.tool.ToolResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import java.util.Map;

/**
 * Calculator tool for mathematical operations
 */
@Slf4j
@Component
public class CalculatorTool implements Tool {
    
    private final ScriptEngine scriptEngine;
    
    public CalculatorTool() {
        ScriptEngineManager manager = new ScriptEngineManager();
        this.scriptEngine = manager.getEngineByName("JavaScript");
    }
    
    @Override
    public String getName() {
        return "calculator";
    }
    
    @Override
    public String getDescription() {
        return "Performs mathematical calculations. Supports basic arithmetic (+, -, *, /), parentheses, and common functions.";
    }
    
    @Override
    public Map<String, ToolParameter> getParameters() {
        return Map.of(
                "expression", ToolParameter.builder()
                        .name("expression")
                        .description("Mathematical expression to evaluate (e.g., '25 * 34 + 10')")
                        .type("string")
                        .required(true)
                        .example("(100 + 50) / 2")
                        .build()
        );
    }
    
    @Override
    public ToolResult execute(Map<String, Object> parameters) {
        try {
            String expression = (String) parameters.get("expression");
            log.info("Calculating: {}", expression);
            
            // Evaluate using JavaScript engine
            Object result = scriptEngine.eval(expression);
            
            log.info("Result: {}", result);
            
            return ToolResult.success(getName(), result);
            
        } catch (Exception e) {
            log.error("Calculation failed", e);
            return ToolResult.failure(getName(), "Calculation error: " + e.getMessage());
        }
    }
}
