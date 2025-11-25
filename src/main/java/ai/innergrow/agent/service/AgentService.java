package ai.innergrow.agent.service;

import ai.innergrow.agent.agents.orchestrator.OrchestratorAgent;
import ai.innergrow.agent.core.agent.AgentContext;
import ai.innergrow.agent.core.agent.AgentResult;
import ai.innergrow.agent.model.dto.ChatRequest;
import ai.innergrow.agent.model.dto.ChatResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Main service for handling chat/agent interactions
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentService {
    
    private final OrchestratorAgent orchestratorAgent;
    
    /**
     * Process a chat request through the multi-agent system
     */
    public ChatResponse chat(ChatRequest request) {
        long startTime = System.currentTimeMillis();
        
        try {
            // Generate conversation ID if not provided
            String conversationId = request.getConversationId();
            if (conversationId == null || conversationId.isEmpty()) {
                conversationId = UUID.randomUUID().toString();
            }
            
            log.info("Processing chat request for conversation: {}", conversationId);
            
            // Build agent context
            AgentContext context = AgentContext.builder()
                    .conversationId(conversationId)
                    .userQuery(request.getQuery())
                    .currentStep("initial")
                    .build();
            
            // Add request context to agent context
            if (request.getContext() != null) {
                request.getContext().forEach(context::setState);
            }
            
            // Execute orchestrator
            AgentResult result = orchestratorAgent.execute(context);
            
            long executionTime = System.currentTimeMillis() - startTime;
            
            // Build response
            ChatResponse.ChatResponseBuilder responseBuilder = ChatResponse.builder()
                    .conversationId(conversationId)
                    .executionTimeMs(executionTime);
            
            if (result.isSuccess()) {
                responseBuilder.message((String) result.getData());
                
                // Extract involved agents from context
                if (context.hasState("agent_chain")) {
                    responseBuilder.involvedAgents(context.getState("agent_chain"));
                }
                
                // Extract used tools if any
                if (context.hasState("used_tools")) {
                    responseBuilder.usedTools(context.getState("used_tools"));
                }
                
                // Extract sources if any
                if (context.hasState("sources")) {
                    responseBuilder.sources(context.getState("sources"));
                }
            } else {
                responseBuilder.message("I apologize, but I encountered an error: " + result.getError());
            }
            
            ChatResponse response = responseBuilder.build();
            log.info("Chat response generated in {}ms", executionTime);
            
            return response;
            
        } catch (Exception e) {
            log.error("Error processing chat request", e);
            return ChatResponse.builder()
                    .message("I apologize, but an unexpected error occurred: " + e.getMessage())
                    .conversationId(request.getConversationId())
                    .executionTimeMs(System.currentTimeMillis() - startTime)
                    .build();
        }
    }
}
