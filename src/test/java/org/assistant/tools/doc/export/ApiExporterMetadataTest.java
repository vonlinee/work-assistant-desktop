package org.assistant.tools.doc.export;

import com.google.gson.Gson;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.assistant.tools.doc.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ApiExporterMetadataTest {

    @TempDir
    Path tempDir;

    @Test
    void exportsMetadataToOpenApi3() throws IOException {
        File output = tempDir.resolve("openapi.yaml").toFile();
        new OpenApiExporter(OpenApiExporter.OpenApiVersion.V3_0).export(buildProject(), output);

        Map<String, Object> spec = map(new Yaml().load(Files.readString(output.toPath())));
        Map<String, Object> operation = operation(spec);

        List<Map<String, Object>> parameters = maps(operation.get("parameters"));
        assertTrue(parameters.stream().anyMatch(param -> "X-Tenant-Id".equals(param.get("name"))
                && "header".equals(param.get("in"))));

        Map<String, Object> requestBody = map(operation.get("requestBody"));
        Map<String, Object> requestContent = map(requestBody.get("content"));
        assertTrue(requestContent.containsKey("application/json"));
        assertTrue(requestContent.containsKey("application/xml"));

        Map<String, Object> created = map(map(operation.get("responses")).get("201"));
        assertTrue(map(created.get("headers")).containsKey("X-Trace-Id"));
        Map<String, Object> responseContent = map(created.get("content"));
        assertTrue(responseContent.containsKey("application/json"));
        assertTrue(responseContent.containsKey("application/problem+json"));
        Map<String, Object> schema = map(map(responseContent.get("application/json")).get("schema"));
        assertTrue(map(schema.get("properties")).containsKey("id"));
        assertTrue(map(schema.get("properties")).containsKey("profile"));
    }

    @Test
    void exportsMetadataToSwagger2() throws IOException {
        File output = tempDir.resolve("swagger.json").toFile();
        new OpenApiExporter(OpenApiExporter.OpenApiVersion.SWAGGER_2).export(buildProject(), output);

        Map<String, Object> spec = map(new Gson().fromJson(Files.readString(output.toPath()), Map.class));
        Map<String, Object> operation = operation(spec);
        assertTrue(list(operation.get("produces")).contains("application/problem+json"));
        assertTrue(maps(operation.get("parameters")).stream()
                .anyMatch(param -> "X-Tenant-Id".equals(param.get("name"))));

        Map<String, Object> created = map(map(operation.get("responses")).get("201"));
        assertTrue(map(created.get("headers")).containsKey("X-Trace-Id"));
        assertEquals("#/definitions/UserResponse", map(created.get("schema")).get("$ref"));
        Map<String, Object> definitions = map(spec.get("definitions"));
        assertTrue(map(map(definitions.get("UserResponse")).get("properties")).containsKey("id"));
    }

    @Test
    void exportsMetadataToYaml() throws IOException {
        File output = tempDir.resolve("api.yaml").toFile();
        new YamlExporter().export(buildProject(), output);

        Map<String, Object> root = map(new Yaml().load(Files.readString(output.toPath())));
        Map<String, Object> api = maps(maps(root.get("groups")).get(0).get("apis")).get(0);
        Map<String, Object> bodyParam = maps(api.get("params")).stream()
                .filter(param -> "body".equals(param.get("in"))).findFirst().orElseThrow();
        assertEquals("displayName", maps(bodyParam.get("fields")).get(0).get("name"));

        Map<String, Object> response = maps(api.get("responses")).get(0);
        assertEquals("201", response.get("statusCode"));
        assertEquals("X-Trace-Id", maps(response.get("headers")).get(0).get("name"));
        assertEquals("id", maps(response.get("fields")).get(0).get("name"));
    }

    @Test
    void exportsMetadataToJson() throws IOException {
        File output = tempDir.resolve("api.json").toFile();
        new JsonExporter().export(buildProject(), output);

        assertMetadataText(Files.readString(output.toPath()));
    }

    @Test
    void exportsMetadataToExcel() throws IOException {
        File output = tempDir.resolve("api.xlsx").toFile();
        new ExcelExporter().export(buildProject(), output);

        StringBuilder text = new StringBuilder();
        DataFormatter formatter = new DataFormatter();
        try (FileInputStream input = new FileInputStream(output); XSSFWorkbook workbook = new XSSFWorkbook(input)) {
            Sheet sheet = workbook.getSheetAt(0);
            for (Row row : sheet) {
                row.forEach(cell -> text.append(formatter.formatCellValue(cell)).append('\n'));
            }
        }
        assertMetadataText(text.toString());
    }

    @Test
    void exportsMetadataToBothDocxLayouts() throws IOException {
        for (DocxExporter.FieldLayout layout : DocxExporter.FieldLayout.values()) {
            File output = tempDir.resolve("api-" + layout.name().toLowerCase() + ".docx").toFile();
            new DocxExporter(layout).export(buildProject(), output);

            StringBuilder text = new StringBuilder();
            try (FileInputStream input = new FileInputStream(output); XWPFDocument document = new XWPFDocument(input)) {
                document.getParagraphs().forEach(paragraph -> text.append(paragraph.getText()).append('\n'));
                document.getTables().forEach(table -> text.append(table.getText()).append('\n'));
            }
            assertMetadataText(text.toString());
        }
    }

    @Test
    void exportsMetadataToMarkdownAndHtml() throws IOException {
        File markdown = tempDir.resolve("api.md").toFile();
        File html = tempDir.resolve("api.html").toFile();
        new MarkdownExporter().export(buildProject(), markdown);
        new HtmlExporter().export(buildProject(), html);

        assertMetadataText(Files.readString(markdown.toPath()));
        assertMetadataText(Files.readString(html.toPath()));
    }

    private void assertMetadataText(String text) {
        assertAll(
                () -> assertTrue(text.contains("X-Tenant-Id")),
                () -> assertTrue(text.contains("displayName")),
                () -> assertTrue(text.contains("201"), () -> "Missing status code in export:\n" + text),
                () -> assertTrue(text.contains("X-Trace-Id")),
                () -> assertTrue(text.contains("application/problem+json")),
                () -> assertTrue(text.contains("id")),
                () -> assertTrue(text.contains("profile")),
                () -> assertTrue(text.contains("email")));
    }

    private ApiProject buildProject() {
        ApiProject project = new ApiProject();
        project.setProjectName("Metadata Export Test");
        project.setVersion("1.0.0");
        project.setBasePath("/demo");

        ApiGroup group = new ApiGroup();
        group.setName("UserApi");

        WebApiInfo api = new WebApiInfo();
        api.setMethod("POST");
        api.setPath("/demo/users");
        api.setSummary("Create user");
        api.setMethodName("createUser");
        api.setReturnType("UserResponse");
        api.setConsumes(List.of("application/json", "application/xml"));
        api.setProduces(List.of("application/json"));

        ApiParam tenantHeader = new ApiParam();
        tenantHeader.setName("X-Tenant-Id");
        tenantHeader.setDataType("String");
        tenantHeader.setIn(ParamLocation.HEADER);
        tenantHeader.setRequired(true);
        tenantHeader.setExample("tenant-1");
        api.addParam(tenantHeader);

        ApiParam body = new ApiParam();
        body.setName("request");
        body.setDataType("CreateUserRequest");
        body.setIn(ParamLocation.BODY);
        body.setRequired(true);
        body.setFields(List.of(field("displayName", "String", true, "User display name")));
        api.addParam(body);

        ApiResponseInfo response = new ApiResponseInfo();
        response.setStatusCode("201");
        response.setDescription("User created");
        response.setDataType("UserResponse");
        response.setMediaTypes(List.of("application/json", "application/problem+json"));

        ApiHeader traceHeader = new ApiHeader();
        traceHeader.setName("X-Trace-Id");
        traceHeader.setDataType("String");
        traceHeader.setDescription("Request trace identifier");
        traceHeader.setRequired(true);
        traceHeader.setExample("trace-123");
        response.addHeader(traceHeader);

        FieldInfo profile = field("profile", "Profile", false, "User profile");
        profile.setChildren(List.of(field("email", "String", true, "Email address")));
        response.setFields(List.of(field("id", "Long", true, "Created user identifier"), profile));
        api.addResponse(response);

        group.addApi(api);
        project.addGroup(group);
        return project;
    }

    private FieldInfo field(String name, String type, boolean required, String description) {
        FieldInfo field = new FieldInfo();
        field.setName(name);
        field.setType(type);
        field.setRequired(required);
        field.setDescription(description);
        return field;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private List<Object> list(Object value) {
        return (List<Object>) value;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> maps(Object value) {
        return (List<Map<String, Object>>) value;
    }

    private Map<String, Object> operation(Map<String, Object> spec) {
        return map(map(map(spec.get("paths")).get("/demo/users")).get("post"));
    }
}
