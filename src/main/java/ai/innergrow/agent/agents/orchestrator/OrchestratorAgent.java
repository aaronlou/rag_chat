package ai.innergrow.agent.agents.orchestrator;

import ai.innergrow.agent.core.agent.*;
import ai.innergrow.agent.agents.router.RouterAgent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Orchestrator Agent - Master controller that coordinates the multi-agent
 * workflow
 * Executes agents in sequence based on routing decisions
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrchestratorAgent implements Agent {

    private final RouterAgent routerAgent;
    private final AgentExecutor agentExecutor;

    // Registry of all available agents
    private final Map<String, Agent> agentRegistry = new HashMap<>();

    private static final String AGENT_ID = "orchestrator-agent";

    // Autowire all agents to populate registry
    @org.springframework.beans.factory.annotation.Autowired
    public void setAgents(List<Agent> agents) {
        for (Agent agent : agents) {
            // Don't register self to avoid recursion if we were to iterate all
            if (!agent.getId().equals(AGENT_ID)) {
                registerAgent(agent);
            }
        }
    }

    @Override
    public String getId() {
        return AGENT_ID;
    }

    @Override
    public AgentCapability getCapability() {
        return AgentCapability.builder()
                .name(AGENT_ID)
                .description("Orchestrates the execution of multiple agents in a workflow")
                .skills(List.of("orchestration", "workflow-management", "coordination"))
                .priority(1000) // Highest priority
                .build();
    }

    @Override
    public AgentResult execute(AgentContext context) {
        try {
            log.info("Orchestrator starting for conversation: {}", context.getConversationId());

            // Step 1: Route the query
            AgentResult routingResult = agentExecutor.execute(routerAgent, context);
            if (!routingResult.isSuccess()) {
                return routingResult;
            }

            // Get agent chain from routing
            @SuppressWarnings("unchecked")
            List<String> agentChain = (List<String>) routingResult.getData();
            log.info("Agent execution chain: {}", agentChain);

            // Step 2: Execute each agent in the chain
            for (String agentName : agentChain) {
                Agent agent = getAgent(agentName);
                if (agent == null) {
                    log.warn("Agent not found: {}, skipping", agentName);
                    continue;
                }

                AgentResult result = agentExecutor.execute(agent, context);
                if (!result.isSuccess()) {
                    log.error("Agent {} failed: {}", agentName, result.getError());
                    // Continue with next agent or fail gracefully
                }
            }

            // Step 3: Get final answer from context
            String finalAnswer = context.getState("final_answer");
            if (finalAnswer == null) {
                finalAnswer = "I apologize, but I couldn't generate a proper answer.";
            }

            return AgentResult.builder()
                    .success(true)
                    .agentId(AGENT_ID)
                    .data(finalAnswer)
                    .build();

        } catch (Exception e) {
            log.error("Orchestrator failed", e);
            return AgentResult.failure(AGENT_ID, e.getMessage());
        }
    }

    @Override
    public boolean canHandle(AgentContext context) {
        return true;
    }

    /**
     * Get agent by name from registry
     */
    private Agent getAgent(String agentName) {
        return agentRegistry.get(agentName);
    }

    /**
     * Register an agent
     */
    public void registerAgent(Agent agent) {
        agentRegistry.put(agent.getId(), agent);
        log.info("Registered agent: {}", agent.getId());
    }
}
