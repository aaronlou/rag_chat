package ai.innergrow.agent.tools.builtin;

import ai.innergrow.agent.core.tool.Tool;
import ai.innergrow.agent.core.tool.ToolParameter;
import ai.innergrow.agent.core.tool.ToolResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * DateTime tool for date/time operations
 */
@Slf4j
@Component
public class DateTimeTool implements Tool {
    
    @Override
    public String getName() {
        return "datetime";
    }
    
    @Override
    public String getDescription() {
        return "Gets current date and time, or formats dates according to specifications.";
    }
    
    @Override
    public Map<String, ToolParameter> getParameters() {
        return Map.of(
                "format", ToolParameter.builder()
                        .name("format")
                        .description("Date format pattern (e.g., 'yyyy-MM-dd HH:mm:ss')")
                        .type("string")
                        .required(false)
                        .defaultValue("yyyy-MM-dd HH:mm:ss")
                        .example("yyyy-MM-dd")
                        .build(),
                "timezone", ToolParameter.builder()
                        .name("timezone")
                        .description("Timezone ID (e.g., 'Asia/Shanghai')")
                        .type("string")
                        .required(false)
                        .defaultValue("system")
                        .example("UTC")
                        .build()
        );
    }
    
    @Override
    public ToolResult execute(Map<String, Object> parameters) {
        try {
            String format = (String) parameters.getOrDefault("format", "yyyy-MM-dd HH:mm:ss");
            String timezone = (String) parameters.getOrDefault("timezone", "system");
            
            log.info("Getting datetime with format: {} and timezone: {}", format, timezone);
            
            LocalDateTime now = LocalDateTime.now(
                    "system".equals(timezone) ? ZoneId.systemDefault() : ZoneId.of(timezone)
            );
            
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(format);
            String result = now.format(formatter);
            
            log.info("DateTime result: {}", result);
            
            return ToolResult.success(getName(), result);
            
        } catch (Exception e) {
            log.error("DateTime operation failed", e);
            return ToolResult.failure(getName(), "DateTime error: " + e.getMessage());
        }
    }
}
