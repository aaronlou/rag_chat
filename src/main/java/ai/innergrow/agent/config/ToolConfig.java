package ai.innergrow.agent.config;

import ai.innergrow.agent.core.tool.ToolRegistry;
import ai.innergrow.agent.tools.builtin.CalculatorTool;
import ai.innergrow.agent.tools.builtin.DateTimeTool;
import ai.innergrow.agent.tools.external.PDFParserTool;
import ai.innergrow.agent.tools.external.ExcelParserTool;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration for registering tools at startup
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class ToolConfig {
    
    private final ToolRegistry toolRegistry;
    private final CalculatorTool calculatorTool;
    private final DateTimeTool dateTimeTool;
    private final PDFParserTool pdfParserTool;
    private final ExcelParserTool excelParserTool;
    
    @PostConstruct
    public void registerTools() {
        log.info("Registering built-in tools...");
        
        toolRegistry.register(calculatorTool);
        toolRegistry.register(dateTimeTool);
        toolRegistry.register(pdfParserTool);
        toolRegistry.register(excelParserTool);
        
        log.info("Registered {} tools", toolRegistry.getAllTools().size());
    }
}
