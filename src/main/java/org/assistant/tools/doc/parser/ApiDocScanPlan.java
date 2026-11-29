package org.assistant.tools.doc.parser;

import org.assistant.tools.doc.ApiDocScanConfig;

import java.nio.file.Path;
import java.util.List;

/**
 * Prepared file discovery result used before parsing starts.
 */
public record ApiDocScanPlan(ProjectInfo projectInfo, ApiDocScanConfig config, int totalJavaFiles,
														 List<Path> effectiveFiles) {

	public ApiDocScanPlan(ProjectInfo projectInfo, ApiDocScanConfig config, int totalJavaFiles, List<Path> effectiveFiles) {
		this.projectInfo = projectInfo;
		this.config = config.copy();
		this.totalJavaFiles = totalJavaFiles;
		this.effectiveFiles = List.copyOf(effectiveFiles);
	}

	@Override
	public ApiDocScanConfig config() {
		return config.copy();
	}

	public int getEffectiveFileCount() {
		return effectiveFiles.size();
	}

	public int getFilteredFileCount() {
		return Math.max(0, totalJavaFiles - effectiveFiles.size());
	}

	public int getWorkerCount() {
		if (effectiveFiles.size() < config.getParallelThreshold()) {
			return 1;
		}
		return Math.clamp(effectiveFiles.size(), 1, config.getThreadCount());
	}
}
