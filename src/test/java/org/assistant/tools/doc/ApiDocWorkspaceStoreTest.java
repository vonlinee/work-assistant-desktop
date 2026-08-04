package org.assistant.tools.doc;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
