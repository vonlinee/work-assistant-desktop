package org.assistant.tools.doc.parser;

import org.dom4j.Document;
import org.dom4j.Element;
import org.dom4j.io.SAXReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Detects the project type and extracts metadata from Maven or Gradle build
 * files.
 */
public class ProjectParser {

    private static final Logger log = LoggerFactory.getLogger(ProjectParser.class);

    /**
     * Parse a project at the given directory.
     *
     * @param projectDir root directory of the project
     * @return project info, never null
     */
    public ProjectInfo parse(Path projectDir) {
        ProjectInfo info = new ProjectInfo();
        info.setProjectRoot(projectDir);

        Path pomXml = projectDir.resolve("pom.xml");
        Path buildGradle = projectDir.resolve("build.gradle");
        Path buildGradleKts = projectDir.resolve("build.gradle.kts");

        if (Files.exists(pomXml)) {
            info.setBuildTool(ProjectInfo.BuildTool.MAVEN);
            parseMaven(pomXml, info);
        } else if (Files.exists(buildGradle)) {
            info.setBuildTool(ProjectInfo.BuildTool.GRADLE);
            parseGradle(buildGradle, info);
        } else if (Files.exists(buildGradleKts)) {
            info.setBuildTool(ProjectInfo.BuildTool.GRADLE);
            parseGradle(buildGradleKts, info);
        }

        // Detect source roots
        detectSourceRoots(projectDir, info);
        detectApplicationConfiguration(projectDir, info);
        if (info.getProjectName() == null || info.getProjectName().isBlank()) {
            info.setProjectName(projectDir.toAbsolutePath().normalize().getFileName().toString());
        }

        return info;
    }

    private void parseMaven(Path pomXml, ProjectInfo info) {
        try {
            SAXReader reader = new SAXReader();
            Document doc = reader.read(pomXml.toFile());
            Element root = doc.getRootElement();

            String name = getElementText(root, "name");
            String artifactId = getElementText(root, "artifactId");
            info.setProjectName(name != null ? name : artifactId);
            info.setVersion(getElementText(root, "version"));
            info.setDescription(getElementText(root, "description"));
        } catch (Exception e) {
            log.warn("Failed to parse pom.xml: {}", e.getMessage());
        }
    }

    private String getElementText(Element parent, String childName) {
        Element child = parent.element(childName);
        return child != null ? child.getTextTrim() : null;
    }

    private void parseGradle(Path buildFile, ProjectInfo info) {
        try {
            String content = Files.readString(buildFile);

            // Extract group/version from simple patterns
            Pattern versionPattern = Pattern.compile("version\\s*[=:]\\s*['\"]([^'\"]+)['\"]");
            Matcher versionMatcher = versionPattern.matcher(content);
            if (versionMatcher.find()) {
                info.setVersion(versionMatcher.group(1));
            }

            Pattern groupPattern = Pattern.compile("group\\s*[=:]\\s*['\"]([^'\"]+)['\"]");
            Matcher groupMatcher = groupPattern.matcher(content);
            if (groupMatcher.find()) {
                info.setProjectName(groupMatcher.group(1));
            }

            // If no name from group, use directory name
            if (info.getProjectName() == null) {
                info.setProjectName(buildFile.getParent().getFileName().toString());
            }
        } catch (Exception e) {
            log.warn("Failed to parse build.gradle: {}", e.getMessage());
        }
    }

    private void detectSourceRoots(Path projectDir, ProjectInfo info) {
        // Standard Maven/Gradle source roots
        String[] candidates = {
                "src/main/java",
                "src/main/kotlin",
                "src/main/groovy"
        };
        for (String candidate : candidates) {
            Path sourceRoot = projectDir.resolve(candidate);
            if (Files.isDirectory(sourceRoot)) {
                info.addSourceRoot(sourceRoot);
            }
        }

        // Multi-module: check immediate subdirectories for source roots
        File[] children = projectDir.toFile().listFiles(File::isDirectory);
        if (children != null) {
            for (File child : children) {
                if (child.getName().startsWith(".") || child.getName().equals("target")
                        || child.getName().equals("build")) {
                    continue;
                }
                for (String candidate : candidates) {
                    Path sourceRoot = child.toPath().resolve(candidate);
                    if (Files.isDirectory(sourceRoot)) {
                        info.addSourceRoot(sourceRoot);
                    }
                }
            }
        }
    }

    private void detectApplicationConfiguration(Path projectDir, ProjectInfo info) {
        Map<String, String> values = new LinkedHashMap<>();
        findConfigurationFiles(projectDir).forEach(file -> {
            Map<String, String> fileValues = readConfiguration(file);
            if (!fileValues.isEmpty()) {
                if (info.getConfigurationFile() == null) {
                    info.setConfigurationFile(file);
                }
                fileValues.forEach(values::putIfAbsent);
            }
        });

        info.setServerPort(values.get("server.port"));
        info.setServerAddress(values.get("server.address"));
        String contextPath = firstNonBlank(
                values.get("server.servlet.context-path"),
                values.get("server.context-path"),
                values.get("spring.webflux.base-path"));
        info.setContextPath(contextPath == null ? "" : contextPath);
    }

    private java.util.List<Path> findConfigurationFiles(Path projectDir) {
        java.util.List<Path> roots = new java.util.ArrayList<>();
        roots.add(projectDir);
        File[] children = projectDir.toFile().listFiles(File::isDirectory);
        if (children != null) {
            for (File child : children) {
                if (!child.getName().startsWith(".") && !"target".equals(child.getName())
                        && !"build".equals(child.getName())) {
                    roots.add(child.toPath());
                }
            }
        }

        java.util.List<Path> files = new java.util.ArrayList<>();
        for (Path root : roots) {
            Path resources = root.resolve("src/main/resources");
            for (String name : new String[] { "application.properties", "application.yml", "application.yaml" }) {
                Path candidate = resources.resolve(name);
                if (Files.isRegularFile(candidate)) {
                    files.add(candidate);
                }
            }
        }
        return files;
    }

    private Map<String, String> readConfiguration(Path file) {
        try {
            String name = file.getFileName().toString();
            if (name.endsWith(".properties")) {
                Properties properties = new Properties();
                try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    properties.load(reader);
                }
                Map<String, String> values = new LinkedHashMap<>();
                properties.stringPropertyNames().forEach(key -> values.put(key, properties.getProperty(key)));
                return values;
            }

            Object yaml = new Yaml().load(Files.readString(file, StandardCharsets.UTF_8));
            Map<String, String> values = new LinkedHashMap<>();
            if (yaml instanceof Map<?, ?> map) {
                flattenYaml("", map, values);
            }
            return values;
        } catch (Exception e) {
            log.warn("Failed to parse application config {}: {}", file, e.getMessage());
            return Map.of();
        }
    }

    private void flattenYaml(String prefix, Map<?, ?> source, Map<String, String> target) {
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            String key = prefix.isEmpty() ? String.valueOf(entry.getKey()) : prefix + "." + entry.getKey();
            if (entry.getValue() instanceof Map<?, ?> nested) {
                flattenYaml(key, nested, target);
            } else if (entry.getValue() != null) {
                target.put(key, String.valueOf(entry.getValue()));
            }
        }
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }
}
