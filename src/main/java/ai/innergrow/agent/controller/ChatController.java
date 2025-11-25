package ai.innergrow.agent.controller;

import ai.innergrow.agent.model.dto.ChatRequest;
import ai.innergrow.agent.model.dto.ChatResponse;
import ai.innergrow.agent.service.AgentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST API for chat interactions
 */
@Slf4j
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {
    
    private final AgentService agentService;
    
    /**
     * Send a chat message
     * POST /api/chat/send
     */
    @PostMapping("/send")
    public ResponseEntity<ChatResponse> sendMessage(@RequestBody ChatRequest request) {
        log.info("Received chat request: {}", request.getQuery());
        
        ChatResponse response = agentService.chat(request);
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Agent system is running");
    }
}
