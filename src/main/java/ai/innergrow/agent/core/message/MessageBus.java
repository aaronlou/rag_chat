package ai.innergrow.agent.core.message;

import ai.innergrow.agent.core.agent.Agent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Event bus for inter-agent communication
 * Agents can publish messages and subscribe to topics
 */
@Slf4j
@Component
public class MessageBus {
    
    private final Map<MessageType, List<MessageHandler>> subscribers = new ConcurrentHashMap<>();
    
    /**
     * Publish a message to all subscribers of the message type
     */
    public void publish(Message message) {
        log.debug("Publishing message: {} from {} to {}", 
                message.getType(), message.getFrom(), message.getTo());
        
        List<MessageHandler> handlers = subscribers.get(message.getType());
        if (handlers != null) {
            handlers.forEach(handler -> {
                try {
                    handler.handle(message);
                } catch (Exception e) {
                    log.error("Error handling message in subscriber", e);
                }
            });
        }
    }
    
    /**
     * Subscribe to a specific message type
     */
    public void subscribe(MessageType type, MessageHandler handler) {
        subscribers.computeIfAbsent(type, k -> new ArrayList<>()).add(handler);
        log.info("Subscribed handler to message type: {}", type);
    }
    
    /**
     * Unsubscribe from a message type
     */
    public void unsubscribe(MessageType type, MessageHandler handler) {
        List<MessageHandler> handlers = subscribers.get(type);
        if (handlers != null) {
            handlers.remove(handler);
        }
    }
    
    /**
     * Functional interface for message handling
     */
    @FunctionalInterface
    public interface MessageHandler {
        void handle(Message message);
    }
}
