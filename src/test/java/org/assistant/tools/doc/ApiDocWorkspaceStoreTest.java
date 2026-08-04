package org.assistant.tools.doc;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiDocWorkspaceStoreTest {

    @Test
    void remembersRecentProjectsAndExportDirectory() throws Exception {
        Path workspace = Files.createTempDirectory("api-doc-workspace");
        ApiDocWorkspaceStore store = new ApiDocWorkspaceStore(workspace);

        Path firstProject = Files.createDirectories(workspace.resolve("project-a"));
        Path secondProject = Files.createDirectories(workspace.resolve("project-b"));
        Path exportDir = Files.createDirectories(workspace.resolve("exports"));

        store.rememberProjectPath(firstProject.toString());
        store.rememberProjectPath(secondProject.toString());
        store.rememberProjectPath(firstProject.toString());
        store.rememberExportDirectory(exportDir.toString());

        assertEquals(firstProject.toAbsolutePath().normalize().toString(), store.getLastProjectPath());
        assertEquals(exportDir.toAbsolutePath().normalize().toString(), store.getDefaultExportDirectory().toString());
        assertEquals(2, store.getRecentProjects().size());
        assertTrue(store.getRecentProjects().contains(secondProject.toAbsolutePath().normalize().toString()));
    }

    @Test
    void fallsBackToWorkspaceDirectoryWhenNothingWasSaved() throws Exception {
        Path workspace = Files.createTempDirectory("api-doc-workspace");
        ApiDocWorkspaceStore store = new ApiDocWorkspaceStore(workspace);

        assertEquals(workspace.toAbsolutePath().normalize().toString(), store.getDefaultExportDirectory().toString());
        assertTrue(store.getRecentProjects().isEmpty());
    }

    @Test
    void persistsGlobalConfigAndUsesProjectOverrideWhenPresent() throws Exception {
        Path workspace = Files.createTempDirectory("api-doc-workspace");
        Path project = Files.createDirectories(workspace.resolve("project"));
        ApiDocWorkspaceStore store = new ApiDocWorkspaceStore(workspace);

        ApiDocScanConfig global = new ApiDocScanConfig();
        global.setIncludePatterns(java.util.List.of("**/*Controller.java"));
        global.setThreadCount(3);
        store.saveGlobalScanConfig(global);

        assertEquals(global.getIncludePatterns(), store.getEffectiveScanConfig(project.toString()).getIncludePatterns());
        assertFalse(store.hasProjectScanConfig(project.toString()));

        ApiDocScanConfig projectConfig = global.copy();
        projectConfig.setExcludePatterns(java.util.List.of("**/internal/**"));
        projectConfig.setThreadCount(6);
        store.saveProjectScanConfig(project.toString(), projectConfig);

        ApiDocWorkspaceStore reloaded = new ApiDocWorkspaceStore(workspace);
        assertTrue(reloaded.hasProjectScanConfig(project.toString()));
        assertEquals(6, reloaded.getEffectiveScanConfig(project.toString()).getThreadCount());
        assertEquals(java.util.List.of("**/internal/**"),
                reloaded.getEffectiveScanConfig(project.toString()).getExcludePatterns());

        reloaded.removeProjectScanConfig(project.toString());
        assertNull(reloaded.getProjectScanConfig(project.toString()));
        assertEquals(3, reloaded.getEffectiveScanConfig(project.toString()).getThreadCount());
    }
}
