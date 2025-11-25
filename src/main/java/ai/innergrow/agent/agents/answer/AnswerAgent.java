package ai.innergrow.agent.agents.answer;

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
 * Answer Generation Agent - Synthesizes final response based on gathered
 * information
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnswerAgent implements Agent {

    private final DashScopeChatModel chatModel;

    private static final String AGENT_ID = "answer-agent";

    private static final String SYSTEM_PROMPT = """
            You are an answer generation agent. Your job is to synthesize information gathered by
            other agents and provide a comprehensive, helpful answer to the user.

            IMPORTANT PRIORITY RULES:
            1. If Knowledge Base Results are provided and relevant, use them as your PRIMARY source
            2. Clearly indicate when your answer is based on the knowledge base (e.g., "根据知识库内容..." or "According to the knowledge base...")
            3. Only use general knowledge if:
               - No knowledge base results are provided, OR
               - Knowledge base results exist but don't answer the question
            4. If using general knowledge (not from knowledge base), indicate this clearly (e.g., "基于一般知识..." or "Based on general knowledge...")

            Answer in the same language as the user's query.
            Be concise, accurate, and helpful.
            """;

    private static final int MAX_CONTEXT_LENGTH = 3000; // Limit context to avoid timeout
    @Override
    public String getId() {
        return AGENT_ID;
    }

    @Override
    public AgentCapability getCapability() {
        return AgentCapability.builder()
                .name(AGENT_ID)
                .description("Generates final answers by synthesizing information from other agents")
                .skills(Arrays.asList("answer-generation", "summarization", "synthesis"))
                .inputType(AgentContext.class)
                .outputType(String.class)
                .priority(1) // Low priority - runs last
                .build();
    }

    @Override
    public AgentResult execute(AgentContext context) {
        try {
            String userQuery = context.getUserQuery();
            log.info("Generating answer for query: {}", userQuery);

            // Gather context from previous agents
            StringBuilder contextBuilder = new StringBuilder();
            contextBuilder.append("User Query: ").append(userQuery).append("\n\n");

            // Add knowledge base results if available
            if (context.hasState("knowledge_results")) {
                String knowledgeResults = (String) context.getState("knowledge_results");
                log.info("Knowledge results available: {} chars", knowledgeResults.length());
                contextBuilder.append("=== PRIMARY SOURCE: Knowledge Base ===").append("\n");
                contextBuilder.append(knowledgeResults).append("\n");
                contextBuilder.append("INSTRUCTION: Use the above knowledge base content as your PRIMARY source. ");
                contextBuilder.append("Only use general knowledge if the above doesn't answer the question.\n\n");
            } else {
                log.warn("No knowledge_results in context - will use general knowledge");
                contextBuilder.append("NOTE: No knowledge base results found. Use general knowledge to answer.\n\n");
            }

            // Add tool results if available
            if (context.hasState("tool_results")) {
                contextBuilder.append("Tool Execution Results:\n");
                contextBuilder.append((String) context.getState("tool_results")).append("\n\n");
            }

            // Add conversation history if available
            if (context.hasState("conversation_history")) {
                contextBuilder.append("Conversation History:\n");
                contextBuilder.append((String) context.getState("conversation_history")).append("\n\n");
            }

            String fullContext = contextBuilder.toString();
            
            // Truncate if context is too long to avoid timeout
            if (fullContext.length() > MAX_CONTEXT_LENGTH) {
                log.warn("Context too long ({} chars), truncating to {}", fullContext.length(), MAX_CONTEXT_LENGTH);
                fullContext = fullContext.substring(0, MAX_CONTEXT_LENGTH) + "\n[Content truncated due to length]";
            }
            
            log.info("Final context length: {} chars", fullContext.length());
            log.debug("Context for answer generation: {}", fullContext);

            // Generate answer using LLM
            Prompt prompt = new Prompt(Arrays.asList(
                    new SystemMessage(SYSTEM_PROMPT),
                    new UserMessage(fullContext)));

            ChatResponse response = chatModel.call(prompt);
            String answer = response.getResult().getOutput().getText();

            log.info("Generated answer: {}", answer);

            // Store answer in context
            context.setState("final_answer", answer);

            return AgentResult.builder()
                    .success(true)
                    .agentId(AGENT_ID)
                    .data(answer)
                    .build();

        } catch (Exception e) {
            log.error("Answer agent failed", e);
            return AgentResult.failure(AGENT_ID, e.getMessage());
        }
    }

    @Override
    public boolean canHandle(AgentContext context) {
        // Answer agent always runs if invoked
        return true;
    }
}
