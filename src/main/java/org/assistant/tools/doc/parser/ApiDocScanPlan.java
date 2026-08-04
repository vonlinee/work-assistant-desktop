package org.assistant.tools.doc.parser;

import org.assistant.tools.doc.ApiDocScanConfig;

import java.nio.file.Path;
import java.util.List;

/**
 * Prepared file discovery result used before parsing starts.
 */
public class ApiDocScanPlan {

    private final ProjectInfo projectInfo;
    private final ApiDocScanConfig config;
    private final int totalJavaFiles;
    private final List<Path> effectiveFiles;

    public ApiDocScanPlan(ProjectInfo projectInfo, ApiDocScanConfig config, int totalJavaFiles, List<Path> effectiveFiles) {
        this.projectInfo = projectInfo;
        this.config = config.copy();
        this.totalJavaFiles = totalJavaFiles;
        this.effectiveFiles = List.copyOf(effectiveFiles);
    }

    public ProjectInfo getProjectInfo() {
        return projectInfo;
    }

    public ApiDocScanConfig getConfig() {
        return config.copy();
    }

    public int getTotalJavaFiles() {
        return totalJavaFiles;
    }

    public int getEffectiveFileCount() {
        return effectiveFiles.size();
    }

    public int getFilteredFileCount() {
        return Math.max(0, totalJavaFiles - effectiveFiles.size());
    }

    public List<Path> getEffectiveFiles() {
        return effectiveFiles;
    }

    public int getWorkerCount() {
        if (effectiveFiles.size() < config.getParallelThreshold()) {
            return 1;
        }
        return Math.min(config.getThreadCount(), Math.max(1, effectiveFiles.size()));
    }
}
