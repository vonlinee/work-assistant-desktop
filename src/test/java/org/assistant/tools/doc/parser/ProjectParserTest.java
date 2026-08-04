package org.assistant.tools.doc.parser;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectParserTest {

    @Test
    void readsProjectMetadataAndSpringBootServerConfiguration() throws Exception {
        Path project = Files.createTempDirectory("api-project-info");
        Files.writeString(project.resolve("pom.xml"), """
                <project>
                    <artifactId>sample-api</artifactId>
                    <name>Sample API</name>
                    <version>2.4.0</version>
                    <description>Project parser fixture</description>
                </project>
                """);
        Path resources = Files.createDirectories(project.resolve("src/main/resources"));
        Files.createDirectories(project.resolve("src/main/java"));
        Path config = resources.resolve("application.yml");
        Files.writeString(config, """
                server:
                  address: 0.0.0.0
                  port: 9092
                  servlet:
                    context-path: /sample
                """);

        ProjectInfo info = new ProjectParser().parse(project);

        assertEquals("Sample API", info.getProjectName());
        assertEquals("2.4.0", info.getVersion());
        assertEquals(ProjectInfo.BuildTool.MAVEN, info.getBuildTool());
        assertEquals("9092", info.getServerPort());
        assertEquals("/sample", info.getContextPath());
        assertEquals("http://localhost:9092/sample", info.getAccessUrl());
        assertEquals(config, info.getConfigurationFile());
        assertTrue(info.getSourceRoots().contains(project.resolve("src/main/java")));
    }
}
