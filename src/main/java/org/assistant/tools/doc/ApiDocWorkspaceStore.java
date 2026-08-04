package org.assistant.tools.doc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Persists API Doc UI state under {@code ~/work-assistant/}.
 */
public final class ApiDocWorkspaceStore {

    private static final Logger log = LoggerFactory.getLogger(ApiDocWorkspaceStore.class);
    private static final String WORKSPACE_DIR_NAME = "work-assistant";
    private static final String DATA_FILE_NAME = "api-doc-state.json";
    private static final int MAX_RECENT_PROJECTS = 10;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ApiDocWorkspaceStore INSTANCE = new ApiDocWorkspaceStore(defaultWorkspaceDirectory());

    private final Path workspaceDirectory;
    private final Path dataFile;
    private ApiDocWorkspaceState state;

    ApiDocWorkspaceStore(Path workspaceDirectory) {
        this.workspaceDirectory = workspaceDirectory;
        this.dataFile = workspaceDirectory.resolve(DATA_FILE_NAME);
        load();
    }

    public static ApiDocWorkspaceStore getInstance() {
        return INSTANCE;
    }

    public synchronized List<String> getRecentProjects() {
        return Collections.unmodifiableList(new ArrayList<>(state.recentProjects));
    }

    public synchronized String getLastProjectPath() {
        return state.recentProjects.isEmpty() ? null : state.recentProjects.get(0);
    }

    public synchronized void rememberProjectPath(String projectPath) {
        String normalized = normalizePath(projectPath);
        if (normalized == null || normalized.isBlank()) {
            return;
        }

        state.recentProjects.removeIf(normalized::equals);
        state.recentProjects.add(0, normalized);
        if (state.recentProjects.size() > MAX_RECENT_PROJECTS) {
            state.recentProjects = new ArrayList<>(state.recentProjects.subList(0, MAX_RECENT_PROJECTS));
        }
        save();
    }

    public synchronized Path getDefaultProjectDirectory() {
        String lastProject = getLastProjectPath();
        return directoryFrom(lastProject).orElse(workspaceDirectory);
    }

    public synchronized Path getDefaultExportDirectory() {
        return directoryFrom(state.lastExportDirectory).orElse(workspaceDirectory);
    }

    public synchronized void rememberExportDirectory(String exportDirectory) {
        String normalized = normalizePath(exportDirectory);
        if (normalized == null || normalized.isBlank()) {
            return;
        }

        state.lastExportDirectory = normalized;
        save();
    }

    public synchronized ApiDocScanConfig getGlobalScanConfig() {
        return state.globalScanConfig.copy();
    }

    public synchronized void saveGlobalScanConfig(ApiDocScanConfig config) {
        state.globalScanConfig = copyOrDefault(config);
        save();
    }

    public synchronized ApiDocScanConfig getProjectScanConfig(String projectPath) {
        String key = normalizePath(projectPath);
        if (key == null || key.isBlank()) {
            return null;
        }

        ApiDocScanConfig config = state.projectScanConfigs.get(key);
        return config == null ? null : config.copy();
    }

    public synchronized ApiDocScanConfig getEffectiveScanConfig(String projectPath) {
        ApiDocScanConfig projectConfig = getProjectScanConfig(projectPath);
        return projectConfig != null ? projectConfig : getGlobalScanConfig();
    }

    public synchronized void saveProjectScanConfig(String projectPath, ApiDocScanConfig config) {
        String key = normalizePath(projectPath);
        if (key == null || key.isBlank()) {
            return;
        }

        state.projectScanConfigs.put(key, copyOrDefault(config));
        save();
    }

    public synchronized void removeProjectScanConfig(String projectPath) {
        String key = normalizePath(projectPath);
        if (key == null || key.isBlank()) {
            return;
        }

        state.projectScanConfigs.remove(key);
        save();
    }

    public synchronized boolean hasProjectScanConfig(String projectPath) {
        String key = normalizePath(projectPath);
        return key != null && state.projectScanConfigs.containsKey(key);
    }

    private void load() {
        try {
            Files.createDirectories(workspaceDirectory);
        } catch (IOException e) {
            log.warn("Failed to create API Doc workspace directory {}", workspaceDirectory, e);
        }

        if (Files.notExists(dataFile)) {
            state = new ApiDocWorkspaceState();
            save();
            return;
        }

        try (Reader reader = Files.newBufferedReader(dataFile, StandardCharsets.UTF_8)) {
            state = GSON.fromJson(reader, ApiDocWorkspaceState.class);
            if (state == null) {
                state = new ApiDocWorkspaceState();
            }
            normalizeState();
        } catch (Exception e) {
            log.warn("Failed to load API Doc workspace state from {}", dataFile, e);
            state = new ApiDocWorkspaceState();
        }
    }

    private void normalizeState() {
        if (state.recentProjects == null) {
            state.recentProjects = new ArrayList<>();
        }
        if (state.globalScanConfig == null) {
            state.globalScanConfig = new ApiDocScanConfig();
        } else {
            state.globalScanConfig = copyOrDefault(state.globalScanConfig);
        }
        if (state.projectScanConfigs == null) {
            state.projectScanConfigs = new LinkedHashMap<>();
        }

        List<String> normalizedProjects = new ArrayList<>();
        for (String project : state.recentProjects) {
            String normalized = normalizePath(project);
            if (normalized != null && !normalized.isBlank() && !normalizedProjects.contains(normalized)) {
                normalizedProjects.add(normalized);
            }
            if (normalizedProjects.size() >= MAX_RECENT_PROJECTS) {
                break;
            }
        }
        state.recentProjects = normalizedProjects;
        state.lastExportDirectory = normalizePath(state.lastExportDirectory);

        Map<String, ApiDocScanConfig> normalizedConfigs = new LinkedHashMap<>();
        for (Map.Entry<String, ApiDocScanConfig> entry : state.projectScanConfigs.entrySet()) {
            String normalizedKey = normalizePath(entry.getKey());
            if (normalizedKey != null && !normalizedKey.isBlank() && entry.getValue() != null) {
                normalizedConfigs.put(normalizedKey, copyOrDefault(entry.getValue()));
            }
        }
        state.projectScanConfigs = normalizedConfigs;
    }

    private void save() {
        try {
            Files.createDirectories(workspaceDirectory);
            try (Writer writer = Files.newBufferedWriter(dataFile, StandardCharsets.UTF_8)) {
                GSON.toJson(state, writer);
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to save API Doc workspace state", e);
        }
    }

    private static Path defaultWorkspaceDirectory() {
        return Path.of(System.getProperty("user.home"), WORKSPACE_DIR_NAME);
    }

    private java.util.Optional<Path> directoryFrom(String value) {
        if (value == null || value.isBlank()) {
            return java.util.Optional.empty();
        }
        try {
            Path path = Path.of(value);
            return Files.isDirectory(path) ? java.util.Optional.of(path) : java.util.Optional.empty();
        } catch (Exception e) {
            return java.util.Optional.empty();
        }
    }

    private String normalizePath(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Path.of(value.trim()).toAbsolutePath().normalize().toString();
        } catch (Exception e) {
            return value.trim();
        }
    }

    private ApiDocScanConfig copyOrDefault(ApiDocScanConfig config) {
        return config == null ? new ApiDocScanConfig() : config.copy();
    }

    private static final class ApiDocWorkspaceState {
        private List<String> recentProjects = new ArrayList<>();
        private String lastExportDirectory;
        private ApiDocScanConfig globalScanConfig = new ApiDocScanConfig();
        private Map<String, ApiDocScanConfig> projectScanConfigs = new LinkedHashMap<>();
    }
}
