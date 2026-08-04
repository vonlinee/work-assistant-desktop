package org.assistant.tools.doc.parser;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Metadata about a parsed project.
 */
public class ProjectInfo {

    public enum BuildTool {
        MAVEN, GRADLE, UNKNOWN
    }

    private String projectName;
    private String version;
    private String description;
    private BuildTool buildTool = BuildTool.UNKNOWN;
    private Path projectRoot;
    private List<Path> sourceRoots = new ArrayList<>();
    private String contextPath;
    private String serverPort = "8080";
    private String serverAddress = "localhost";
    private Path configurationFile;

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BuildTool getBuildTool() {
        return buildTool;
    }

    public void setBuildTool(BuildTool buildTool) {
        this.buildTool = buildTool;
    }

    public Path getProjectRoot() {
        return projectRoot;
    }

    public void setProjectRoot(Path projectRoot) {
        this.projectRoot = projectRoot;
    }

    public List<Path> getSourceRoots() {
        return sourceRoots;
    }

    public void setSourceRoots(List<Path> sourceRoots) {
        this.sourceRoots = sourceRoots;
    }

    public String getContextPath() {
        return contextPath;
    }

    public void setContextPath(String contextPath) {
        this.contextPath = contextPath;
    }

    public String getServerPort() {
        return serverPort;
    }

    public void setServerPort(String serverPort) {
        if (serverPort != null && !serverPort.isBlank()) {
            this.serverPort = serverPort.trim();
        }
    }

    public String getServerAddress() {
        return serverAddress;
    }

    public void setServerAddress(String serverAddress) {
        if (serverAddress != null && !serverAddress.isBlank()) {
            this.serverAddress = serverAddress.trim();
        }
    }

    public Path getConfigurationFile() {
        return configurationFile;
    }

    public void setConfigurationFile(Path configurationFile) {
        this.configurationFile = configurationFile;
    }

    /**
     * Returns the local HTTP base URL assembled from the detected server config.
     */
    public String getAccessUrl() {
        String host = "0.0.0.0".equals(serverAddress) ? "localhost" : serverAddress;
        String path = contextPath == null || contextPath.isBlank() || "/".equals(contextPath)
                ? "" : (contextPath.startsWith("/") ? contextPath : "/" + contextPath);
        return "http://" + host + ":" + serverPort + path;
    }

    public void addSourceRoot(Path sourceRoot) {
        this.sourceRoots.add(sourceRoot);
    }
}
