package ai.innergrow.agent.agents.tool;

import ai.innergrow.agent.core.agent.*;
import ai.innergrow.agent.core.tool.Tool;
import ai.innergrow.agent.core.tool.ToolExecutor;
import ai.innergrow.agent.core.tool.ToolRegistry;
import ai.innergrow.agent.core.tool.ToolResult;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Tool Agent - Selects and executes appropriate tools based on user query
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ToolAgent implements Agent {

    private final DashScopeChatModel chatModel;
    private final ToolRegistry toolRegistry;
    private final ToolExecutor toolExecutor;

    private static final String AGENT_ID = "tool-agent";

    @Override
    public String getId() {
        return AGENT_ID;
    }

    @Override
    public AgentCapability getCapability() {
        return AgentCapability.builder()
                .name(AGENT_ID)
                .description("Selects and executes tools to perform specific tasks")
                .skills(Arrays.asList("tool-selection", "tool-execution", "task-automation"))
                .inputType(String.class)
                .outputType(Map.class)
                .priority(50)
                .build();
    }

    @Override
    public AgentResult execute(AgentContext context) {
        try {
            String userQuery = context.getUserQuery();
            log.info("Tool agent processing query: {}", userQuery);

            // Get available tools
            List<Tool> availableTools = toolRegistry.getAllTools();
            if (availableTools.isEmpty()) {
                log.warn("No tools available");
                return AgentResult.success(AGENT_ID, "No tools available");
            }

            // Build tool descriptions for LLM
            String toolDescriptions = availableTools.stream()
                    .map(tool -> String.format("- %s: %s", tool.getName(), tool.getDescription()))
                    .collect(Collectors.joining("\n"));

            // Use LLM to determine which tool(s) to use
            String systemPrompt = String.format("""
                    You are a tool selection agent. Analyze the user's query and determine which tool to use.

                    Available tools:
                    %s

                    If a tool is needed, respond in this exact format:
                    TOOL: tool_name
                    PARAMS: {"param1": "value1", "param2": "value2"}

                    If no tool is needed, respond with:
                    NO_TOOL

                    Example for calculation:
                    TOOL: calculator
                    PARAMS: {"expression": "25 * 34"}
                    """, toolDescriptions);

            Prompt prompt = new Prompt(Arrays.asList(
                    new SystemMessage(systemPrompt),
                    new UserMessage(userQuery)));

            ChatResponse response = chatModel.call(prompt);
            String decision = response.getResult().getOutput().getText().trim();

            log.info("Tool selection decision: {}", decision);

            // Parse the decision
            if (decision.startsWith("NO_TOOL")) {
                context.setState("tool_results", "No tool needed");
                return AgentResult.success(AGENT_ID, "No tool execution needed");
            }

            // Extract tool name and parameters
            String toolName = extractToolName(decision);
            Map<String, Object> params = extractParams(decision);

            if (toolName == null) {
                log.warn("Could not extract tool name from decision");
                return AgentResult.success(AGENT_ID, "No valid tool identified");
            }

            // Execute the tool
            log.info("Executing tool: {} with params: {}", toolName, params);
            ToolResult toolResult = toolExecutor.execute(toolName, params);

            // Store result in context
            String resultText = toolResult.isSuccess()
                    ? String.format("Tool %s executed successfully. Result: %s", toolName, toolResult.getData())
                    : String.format("Tool %s failed: %s", toolName, toolResult.getError());

            context.setState("tool_results", resultText);
            context.setState("used_tools", Arrays.asList(toolName));

            return AgentResult.success(AGENT_ID, toolResult);

        } catch (Exception e) {
            log.error("Tool agent failed", e);
            return AgentResult.failure(AGENT_ID, e.getMessage());
        }
    }

    @Override
    public boolean canHandle(AgentContext context) {
        return true;
    }

    /**
     * Extract tool name from LLM response
     */
    private String extractToolName(String decision) {
        try {
            String[] lines = decision.split("\n");
            for (String line : lines) {
                if (line.startsWith("TOOL:")) {
                    return line.substring(5).trim();
                }
            }
            return null;
        } catch (Exception e) {
            log.error("Error extracting tool name", e);
            return null;
        }
    }

    /**
     * Extract parameters from LLM response using Jackson
     */
    private Map<String, Object> extractParams(String decision) {
        try {
            String[] lines = decision.split("\n");
            for (String line : lines) {
                if (line.startsWith("PARAMS:")) {
                    String jsonStr = line.substring(7).trim();
                    com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                    return mapper.readValue(jsonStr,
                            new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {
                            });
                }
            }
        } catch (Exception e) {
            log.error("Error parsing tool parameters JSON", e);
        }
        return new HashMap<>();
    }
}
