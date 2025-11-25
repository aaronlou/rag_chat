package ai.innergrow.agent.core.agent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Executes agents with timeout and error handling
 */
@Slf4j
@Component
public class AgentExecutor {
    
    private static final long DEFAULT_TIMEOUT_SECONDS = 30;
    
    /**
     * Execute an agent synchronously
     */
    public AgentResult execute(Agent agent, AgentContext context) {
        try {
            log.info("Executing agent: {} for conversation: {}", 
                    agent.getId(), context.getConversationId());
            
            AgentResult result = agent.execute(context);
            
            log.info("Agent {} completed with success: {}", 
                    agent.getId(), result.isSuccess());
            
            return result;
            
        } catch (Exception e) {
            log.error("Agent {} execution failed", agent.getId(), e);
            return AgentResult.failure(agent.getId(), e.getMessage());
        }
    }
    
    /**
     * Execute an agent asynchronously with timeout
     */
    public CompletableFuture<AgentResult> executeAsync(Agent agent, AgentContext context) {
        return executeAsync(agent, context, DEFAULT_TIMEOUT_SECONDS);
    }
    
    /**
     * Execute an agent asynchronously with custom timeout
     */
    public CompletableFuture<AgentResult> executeAsync(Agent agent, AgentContext context, long timeoutSeconds) {
        return CompletableFuture.supplyAsync(() -> execute(agent, context))
                .orTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .exceptionally(throwable -> {
                    log.error("Agent {} execution timeout or failed", agent.getId(), throwable);
                    return AgentResult.failure(agent.getId(), 
                            "Execution timeout or error: " + throwable.getMessage());
                });
    }
}
