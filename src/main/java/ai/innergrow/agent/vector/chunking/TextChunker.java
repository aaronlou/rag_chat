package ai.innergrow.agent.vector.chunking;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits text into chunks for embedding
 */
@Slf4j
@Component
public class TextChunker {

    private static final int DEFAULT_CHUNK_SIZE = 1000;  // Increased from 500 to reduce chunk count
    private static final int DEFAULT_OVERLAP = 100;       // Increased proportionally
    private static final int MAX_BOUNDARY_SEARCH = 200; // Limit backward search for performance

    /**
     * Split text into chunks with overlap
     * 
     * @param text      Input text
     * @param chunkSize Size of each chunk (in characters)
     * @param overlap   Overlap between chunks
     * @return List of text chunks
     */
    public List<String> chunk(String text, int chunkSize, int overlap) {
        if (text == null || text.isEmpty()) {
            return new ArrayList<>();
        }

        // Validate parameters
        if (chunkSize <= 0 || overlap < 0 || overlap >= chunkSize) {
            log.warn("Invalid chunk parameters: chunkSize={}, overlap={}. Using defaults.", chunkSize, overlap);
            chunkSize = DEFAULT_CHUNK_SIZE;
            overlap = DEFAULT_OVERLAP;
        }

        int textLength = text.length();
        log.info("text length: {}", textLength);
        // Safety check: if text is extremely large, increase chunk size to avoid OOM
        if (textLength > 100000) { // More than 100KB text
            int adjustedChunkSize = Math.max(chunkSize, 2000); // Use at least 2000 chars per chunk
            log.warn("Large text detected ({} chars). Adjusting chunk size from {} to {} to prevent memory issues.", 
                     textLength, chunkSize, adjustedChunkSize);
            chunkSize = adjustedChunkSize;
        }
        
        // Pre-calculate approximate capacity to avoid ArrayList resizing
        int estimatedChunkCount = Math.max(1, (textLength / (chunkSize - overlap)) + 1);
        
        // Additional safety: cap maximum chunk count
        if (estimatedChunkCount > 200) {
            log.warn("Estimated chunk count ({}) exceeds safe limit. Increasing chunk size to reduce count.", 
                     estimatedChunkCount);
            chunkSize = Math.max(chunkSize, textLength / 100); // Max 100 chunks
            estimatedChunkCount = Math.max(1, (textLength / (chunkSize - overlap)) + 1);
        }
        
        List<String> chunks = new ArrayList<>(estimatedChunkCount);

        int start = 0;
        while (start < textLength) {
            int end = Math.min(start + chunkSize, textLength);

            // Try to break at sentence boundary (only if not at end)
            if (end < textLength) {
                // Limit backward search to avoid performance issues
                int searchStart = Math.max(start, end - MAX_BOUNDARY_SEARCH);

                int lastPeriod = text.lastIndexOf('.', end);
                if (lastPeriod < searchStart)
                    lastPeriod = -1;

                int lastNewline = text.lastIndexOf('\n', end);
                if (lastNewline < searchStart)
                    lastNewline = -1;

                int breakPoint = Math.max(lastPeriod, lastNewline);

                if (breakPoint > start) {
                    end = breakPoint + 1;
                }
            }

            // Skip leading/trailing whitespace without creating substring first
            int actualStart = start;
            int actualEnd = end;

            // Skip leading whitespace
            while (actualStart < actualEnd && Character.isWhitespace(text.charAt(actualStart))) {
                actualStart++;
            }

            // Skip trailing whitespace
            while (actualEnd > actualStart && Character.isWhitespace(text.charAt(actualEnd - 1))) {
                actualEnd--;
            }

            // Only create substring if chunk is non-empty
            if (actualStart < actualEnd) {
                chunks.add(text.substring(actualStart, actualEnd));
            }

            start = end - overlap;
        }

        log.info("Split text of {} chars into {} chunks (avg chunk size: {} chars)", 
                 textLength, chunks.size(), chunks.isEmpty() ? 0 : textLength / chunks.size());
        return chunks;
    }

    /**
     * Chunk text with default parameters
     */
    public List<String> chunk(String text) {
        return chunk(text, DEFAULT_CHUNK_SIZE, DEFAULT_OVERLAP);
    }
}
