package org.assistant.tools.doc.parser;

import org.assistant.tools.doc.ApiDocScanConfig;
import org.assistant.tools.doc.ApiProject;
import org.junit.jupiter.api.RepeatedTest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WebApiScannerTest {

    @RepeatedTest(10)
    void filtersFilesAndReportsParallelParseProgress() throws Exception {
        Path projectRoot = Files.createTempDirectory("api-doc-scanner");
        Path sourceRoot = Files.createDirectories(projectRoot.resolve("src/main/java/com/example"));
        Files.writeString(sourceRoot.resolve("UserController.java"), controllerSource("UserController", "/users"));
        Files.writeString(sourceRoot.resolve("OrderController.java"), controllerSource("OrderController", "/orders"));
        Files.writeString(sourceRoot.resolve("IgnoredController.java"), controllerSource("IgnoredController", "/ignored"));
        Files.writeString(sourceRoot.resolve("Helper.java"), "package com.example; class Helper {}");

        ProjectInfo projectInfo = new ProjectInfo();
        projectInfo.setProjectName("scanner-test");
        projectInfo.setProjectRoot(projectRoot);
        projectInfo.setSourceRoots(List.of(projectRoot.resolve("src/main/java")));

        ApiDocScanConfig config = new ApiDocScanConfig();
        config.setIncludePatterns(List.of("**/*Controller.java"));
        config.setExcludePatterns(List.of("**/IgnoredController.java"));
        config.setParallelThreshold(1);
        config.setThreadCount(2);

        WebApiScanner scanner = new WebApiScanner();
        ApiDocScanPlan plan = scanner.createScanPlan(projectInfo, config);

        assertEquals(4, plan.getTotalJavaFiles());
        assertEquals(2, plan.getEffectiveFileCount());
        assertEquals(2, plan.getFilteredFileCount());
        assertEquals(2, plan.getWorkerCount());

        AtomicInteger progress = new AtomicInteger();
        ApiProject project = scanner.scan(plan, (completed, total, file) -> {
            progress.set(completed);
            assertEquals(2, total);
        });

        assertEquals(2, progress.get());
        assertEquals(2, project.getGroups().size());
        assertEquals(2, project.getGroups().stream().mapToInt(group -> group.getApis().size()).sum());
    }

    private static String controllerSource(String className, String path) {
        return """
                package com.example;
                import org.springframework.web.bind.annotation.GetMapping;
                import org.springframework.web.bind.annotation.RestController;

                @RestController
                class %s {
                    @GetMapping("%s")
                    String get() { return "ok"; }
                }
                """.formatted(className, path);
    }
}
