package org.assistant.tools.doc.parser;

import lombok.Getter;
import lombok.Setter;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Metadata about a parsed project.
 */
@Setter
@Getter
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

	public void setServerPort(String serverPort) {
        if (serverPort != null && !serverPort.isBlank()) {
            this.serverPort = serverPort.trim();
        }
    }

	public void setServerAddress(String serverAddress) {
        if (serverAddress != null && !serverAddress.isBlank()) {
            this.serverAddress = serverAddress.trim();
        }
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
