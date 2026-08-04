package org.assistant.tools.doc.parser;

import org.assistant.tools.doc.ApiDocScanConfig;
import org.assistant.tools.doc.ApiProject;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WebApiScannerTest {

    @Test
    void resolvesRequestAndDocumentedResponseFields() throws Exception {
        Path projectRoot = Files.createTempDirectory("api-doc-fields");
        Path sourceRoot = Files.createDirectories(projectRoot.resolve("src/main/java/com/example"));
        Files.writeString(sourceRoot.resolve("UserDto.java"), """
                package com.example;
                class UserDto {
                    /** User name. */
                    String name;
                    /** Account age. */
                    Integer age;
                }
                """);
        Files.writeString(sourceRoot.resolve("ApiResult.java"), """
                package com.example;
                class ApiResult<T> {
                    Integer code;
                    T data;
                    String message;
                }
                """);
        Files.writeString(sourceRoot.resolve("UserController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import io.swagger.v3.oas.annotations.media.*;
                import io.swagger.v3.oas.annotations.responses.*;

                @RestController
                class UserController {
                    @PostMapping(value = "/users", consumes = "application/json", produces = "application/json")
                    @ApiResponse(responseCode = "201", description = "Created",
                        content = @Content(schema = @Schema(implementation = UserDto.class)))
                    ApiResult<List<UserDto>> create(@RequestBody UserDto request) { return null; }
                }
                """);

        ProjectInfo projectInfo = new ProjectInfo();
        projectInfo.setProjectName("field-test");
        projectInfo.setProjectRoot(projectRoot);
        projectInfo.setSourceRoots(List.of(projectRoot.resolve("src/main/java")));

        WebApiScanner scanner = new WebApiScanner();
        ApiProject project = scanner.scan(scanner.createScanPlan(projectInfo, new ApiDocScanConfig()), null);
        var api = project.getGroups().get(0).getApis().get(0);

        assertEquals("src/main/java/com/example/UserController.java", project.getGroups().get(0).getSourceFile());
        assertEquals(2, api.getParams().get(0).getFields().size());
        assertEquals(3, api.getReturnTypeFields().size());
        var data = api.getReturnTypeFields().stream()
                .filter(field -> "data".equals(field.getName())).findFirst().orElseThrow();
        assertEquals("List<UserDto>", data.getType());
        assertEquals(2, data.getChildren().size());
        assertEquals(2, api.getResponses().get(0).getFields().size());
        assertEquals("name", api.getResponses().get(0).getFields().get(0).getName());
    }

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
        assertEquals(List.of(
                "src/main/java/com/example/OrderController.java",
                "src/main/java/com/example/UserController.java"),
                project.getGroups().stream().map(group -> group.getSourceFile()).sorted().toList());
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
