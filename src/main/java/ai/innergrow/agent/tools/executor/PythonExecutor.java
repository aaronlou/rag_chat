package ai.innergrow.agent.tools.executor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Executor for Python scripts with proper environment setup
 */
@Slf4j
@Component
public class PythonExecutor extends ProcessExecutor {
    
    @Value("${python.executable:python3}")
    private String pythonExecutable;
    
    @Value("${python.scripts.dir:src/main/resources/tools/python}")
    private String scriptsDirectory;
    
    /**
     * Execute a Python script
     * @param scriptName Script filename (e.g., "pdf_parser.py")
     * @param args Script arguments
     * @return Execution result
     */
    public ExecutionResult executeScript(String scriptName, List<String> args) {
        return executeScript(scriptName, args, DEFAULT_TIMEOUT_SECONDS);
    }
    
    /**
     * Execute a Python script with custom timeout
     * @param scriptName Script filename
     * @param args Script arguments
     * @param timeoutSeconds Timeout in seconds
     * @return Execution result
     */
    public ExecutionResult executeScript(String scriptName, List<String> args, long timeoutSeconds) {
        return executeScript(scriptName, args, timeoutSeconds, null);
    }
    
    /**
     * Execute a Python script with custom timeout and environment
     * @param scriptName Script filename
     * @param args Script arguments
     * @param timeoutSeconds Timeout in seconds
     * @param additionalEnv Additional environment variables
     * @return Execution result
     */
    public ExecutionResult executeScript(
            String scriptName, 
            List<String> args, 
            long timeoutSeconds,
            Map<String, String> additionalEnv) {
        
        try {
            // Build script path
            String scriptPath = new File(scriptsDirectory, scriptName).getAbsolutePath();
            
            // Verify script exists
            File scriptFile = new File(scriptPath);
            if (!scriptFile.exists()) {
                log.error("Python script not found: {}", scriptPath);
                return ExecutionResult.builder()
                        .success(false)
                        .error("Script not found: " + scriptPath)
                        .exitCode(-1)
                        .build();
            }
            
            // Build command
            List<String> command = new ArrayList<>();
            command.add(pythonExecutable);
            command.add(scriptPath);
            if (args != null) {
                command.addAll(args);
            }
            
            // Build environment
            Map<String, String> environment = new HashMap<>();
            if (additionalEnv != null) {
                environment.putAll(additionalEnv);
            }
            
            // Add Python path
            environment.put("PYTHONUNBUFFERED", "1"); // Disable output buffering
            
            // Execute
            ExecutionParams params = ExecutionParams.builder()
                    .command(command)
                    .workingDirectory(scriptsDirectory)
                    .environment(environment)
                    .timeoutSeconds(timeoutSeconds)
                    .build();
            
            return executeProcess(params);
            
        } catch (Exception e) {
            log.error("Failed to execute Python script: {}", scriptName, e);
            return ExecutionResult.builder()
                    .success(false)
                    .error("Execution failed: " + e.getMessage())
                    .exitCode(-1)
                    .build();
        }
    }
    
    /**
     * Check if Python is available
     * @return true if Python is installed and accessible
     */
    public boolean isPythonAvailable() {
        try {
            ExecutionParams params = ExecutionParams.builder()
                    .command(List.of(pythonExecutable, "--version"))
                    .timeoutSeconds(5)
                    .build();
            
            ExecutionResult result = executeProcess(params);
            boolean available = result.isSuccess();
            
            if (available) {
                log.info("Python available: {}", result.getOutput().trim());
            } else {
                log.warn("Python not available: {}", result.getError());
            }
            
            return available;
            
        } catch (Exception e) {
            log.error("Failed to check Python availability", e);
            return false;
        }
    }
}
