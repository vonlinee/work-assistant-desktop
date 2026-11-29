package org.assistant.tools.doc;

import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

/**
 * File discovery and parsing settings for the API Doc tool.
 */
@Getter
public class ApiDocScanConfig {

    private List<String> includePatterns = new ArrayList<>(List.of("**/*.java"));
    private List<String> excludePatterns = new ArrayList<>(List.of(
            "**/target/**",
            "**/build/**",
            "**/.git/**",
            "**/generated/**",
            "**/generated-sources/**"));
    private int threadCount = Math.clamp(Runtime.getRuntime().availableProcessors(), 1, 4);
    private int parallelThreshold = 50;

	public void setIncludePatterns(List<String> includePatterns) {
        this.includePatterns = includePatterns != null ? new ArrayList<>(includePatterns) : new ArrayList<>();
    }

	public void setExcludePatterns(List<String> excludePatterns) {
        this.excludePatterns = excludePatterns != null ? new ArrayList<>(excludePatterns) : new ArrayList<>();
    }

	public void setThreadCount(int threadCount) {
        this.threadCount = Math.max(1, threadCount);
    }

	public void setParallelThreshold(int parallelThreshold) {
        this.parallelThreshold = Math.max(1, parallelThreshold);
    }

    public ApiDocScanConfig copy() {
        ApiDocScanConfig copy = new ApiDocScanConfig();
        copy.setIncludePatterns(includePatterns);
        copy.setExcludePatterns(excludePatterns);
        copy.setThreadCount(threadCount);
        copy.setParallelThreshold(parallelThreshold);
        return copy;
    }
}
