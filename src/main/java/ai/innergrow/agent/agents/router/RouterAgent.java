package ai.innergrow.agent.agents.router;

import ai.innergrow.agent.core.agent.*;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * Router Agent - Analyzes user intent and routes to appropriate agents
 * Uses LLM to understand what the user wants
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RouterAgent implements Agent {
    
    private final DashScopeChatModel chatModel;
    
    private static final String AGENT_ID = "router-agent";
    
    private static final String SYSTEM_PROMPT = """
            You are a routing agent in a multi-agent system. Your job is to analyze the user's query 
            and determine which specialized agent(s) should handle it.
            
            Available agents:
            - knowledge-agent: Searches the knowledge base for information (ALWAYS use this first for any factual question)
            - tool-agent: Executes tools and external scripts (calculator, datetime, file parsing)
            - memory-agent: Retrieves conversation history and context
            - answer-agent: Generates final answers based on gathered information (ALWAYS include at the end)
            
            IMPORTANT RULES:
            1. For ANY question that might be answerable from documents/knowledge, ALWAYS include knowledge-agent first
            2. Only skip knowledge-agent if the query is purely computational (math) or time-related
            3. ALWAYS include answer-agent at the end to synthesize the response
            4. The knowledge-agent will check the knowledge base; if nothing is found, the answer-agent will use general knowledge
            
            Analyze the query and respond with ONLY the agent name(s) needed, separated by commas.
            If multiple agents are needed, list them in execution order.
            
            Examples:
            - "What is machine learning?" -> knowledge-agent,answer-agent
            - "信用风险是什么?" -> knowledge-agent,answer-agent
            - "Calculate 25 * 34" -> tool-agent,answer-agent
            - "What did we discuss yesterday?" -> memory-agent,answer-agent
            - "Search for Python tutorials and calculate the average rating" -> knowledge-agent,tool-agent,answer-agent
            - "与经营要素相关的因素有哪些" -> knowledge-agent,answer-agent
            """;
    
    @Override
    public String getId() {
        return AGENT_ID;
    }
    
    @Override
    public AgentCapability getCapability() {
        return AgentCapability.builder()
                .name(AGENT_ID)
                .description("Routes user queries to appropriate specialized agents")
                .skills(Arrays.asList("intent-analysis", "routing", "orchestration"))
                .inputType(String.class)
                .outputType(List.class)
                .priority(100) // Highest priority - always runs first
                .build();
    }
    
    @Override
    public AgentResult execute(AgentContext context) {
        try {
            String userQuery = context.getUserQuery();
            log.info("Routing query: {}", userQuery);
            
            // Use LLM to determine routing
            Prompt prompt = new Prompt(Arrays.asList(
                    new SystemMessage(SYSTEM_PROMPT),
                    new UserMessage(userQuery)
            ));
            
            ChatResponse response = chatModel.call(prompt);
            String routingDecision = response.getResult().getOutput().getText().trim();
            
            log.info("Routing decision: {}", routingDecision);
            
            // Parse agent names
            List<String> agentChain = Arrays.stream(routingDecision.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
            
            // Store routing decision in context
            context.setState("agent_chain", agentChain);
            context.setState("current_agent_index", 0);
            
            return AgentResult.builder()
                    .success(true)
                    .agentId(AGENT_ID)
                    .data(agentChain)
                    .nextAgent(agentChain.isEmpty() ? null : agentChain.get(0))
                    .build();
                    
        } catch (Exception e) {
            log.error("Router agent failed", e);
            return AgentResult.failure(AGENT_ID, e.getMessage());
        }
    }
    
    @Override
    public boolean canHandle(AgentContext context) {
        // Router always runs first
        return true;
    }
}
