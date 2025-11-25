package ai.innergrow.agent.tools.executor;

import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Base class for executing external processes with safety measures
 */
@Slf4j
public abstract class ProcessExecutor {
    
    protected static final long DEFAULT_TIMEOUT_SECONDS = 300; // 5 minutes
    protected static final long MAX_OUTPUT_SIZE = 10 * 1024 * 1024; // 10MB
    
    /**
     * Execute a process with given parameters
     * @param params Execution parameters
     * @return Execution result
     */
    protected ExecutionResult executeProcess(ExecutionParams params) {
        Process process = null;
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        
        long startTime = System.currentTimeMillis();
        
        try {
            log.info("Executing command: {}", String.join(" ", params.getCommand()));
            
            // Build process
            ProcessBuilder builder = new ProcessBuilder(params.getCommand());
            
            // Set working directory if specified
            if (params.getWorkingDirectory() != null) {
                builder.directory(new File(params.getWorkingDirectory()));
            }
            
            // Set environment variables if specified
            if (params.getEnvironment() != null) {
                builder.environment().putAll(params.getEnvironment());
            }
            
            // Redirect error stream
            builder.redirectErrorStream(false);
            
            // Start process
            process = builder.start();
            
            // Read output streams
            BufferedReader outputReader = new BufferedReader(
                    new InputStreamReader(process.getInputStream())
            );
            BufferedReader errorReader = new BufferedReader(
                    new InputStreamReader(process.getErrorStream())
            );
            
            // Wait for process to complete with timeout
            boolean completed = process.waitFor(
                    params.getTimeoutSeconds(), 
                    TimeUnit.SECONDS
            );
            
            // Read output
            String line;
            while ((line = outputReader.readLine()) != null) {
                if (output.length() + line.length() > MAX_OUTPUT_SIZE) {
                    log.warn("Output size limit reached, truncating");
                    break;
                }
                output.append(line).append("\n");
            }
            
            // Read error
            while ((line = errorReader.readLine()) != null) {
                if (error.length() + line.length() > MAX_OUTPUT_SIZE) {
                    break;
                }
                error.append(line).append("\n");
            }
            
            long executionTime = System.currentTimeMillis() - startTime;
            
            if (!completed) {
                log.error("Process timed out after {} seconds", params.getTimeoutSeconds());
                process.destroyForcibly();
                return ExecutionResult.builder()
                        .success(false)
                        .output(output.toString())
                        .error("Process timed out after " + params.getTimeoutSeconds() + " seconds")
                        .exitCode(-1)
                        .executionTimeMs(executionTime)
                        .build();
            }
            
            int exitCode = process.exitValue();
            boolean success = exitCode == 0;
            
            log.info("Process completed with exit code: {} in {}ms", exitCode, executionTime);
            
            return ExecutionResult.builder()
                    .success(success)
                    .output(output.toString())
                    .error(error.toString())
                    .exitCode(exitCode)
                    .executionTimeMs(executionTime)
                    .build();
                    
        } catch (Exception e) {
            log.error("Process execution failed", e);
            long executionTime = System.currentTimeMillis() - startTime;
            
            return ExecutionResult.builder()
                    .success(false)
                    .output(output.toString())
                    .error("Execution failed: " + e.getMessage())
                    .exitCode(-1)
                    .executionTimeMs(executionTime)
                    .build();
                    
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }
    
    /**
     * Parameters for process execution
     */
    @Data
    @Builder
    public static class ExecutionParams {
        private List<String> command;
        private String workingDirectory;
        private java.util.Map<String, String> environment;
        
        @Builder.Default
        private long timeoutSeconds = DEFAULT_TIMEOUT_SECONDS;
    }
    
    /**
     * Result of process execution
     */
    @Data
    @Builder
    public static class ExecutionResult {
        private boolean success;
        private String output;
        private String error;
        private int exitCode;
        private long executionTimeMs;
    }
}
