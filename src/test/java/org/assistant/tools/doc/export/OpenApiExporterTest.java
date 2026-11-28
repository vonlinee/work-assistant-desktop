package org.assistant.tools.doc.export;

import org.assistant.tools.doc.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiExporterTest {

    @TempDir
    Path tempDir;

    @Test
    void testExportOpenApi30() throws IOException {
        ApiProject project = buildSampleProject();
        File output = tempDir.resolve("openapi30.yaml").toFile();

        OpenApiExporter exporter = new OpenApiExporter(OpenApiExporter.OpenApiVersion.V3_0);
        assertEquals("OpenAPI 3.0", exporter.getFormatName());
        assertEquals("yaml", exporter.getFileExtension());

        exporter.export(project, output);

        String content = Files.readString(output.toPath());
        assertFalse(content.isEmpty());

        // Parse and verify structure
        Yaml yaml = new Yaml();
        @SuppressWarnings("unchecked")
        Map<String, Object> spec = yaml.load(content);

        assertEquals("3.0.3", spec.get("openapi"));

        @SuppressWarnings("unchecked")
        Map<String, Object> info = (Map<String, Object>) spec.get("info");
        assertEquals("Test Project", info.get("title"));
        assertEquals("1.0.0", info.get("version"));

        @SuppressWarnings("unchecked")
        Map<String, Object> paths = (Map<String, Object>) spec.get("paths");
        assertTrue(paths.containsKey("/api/users"));
        assertTrue(paths.containsKey("/api/users/{id}"));

        // Check GET /api/users
        @SuppressWarnings("unchecked")
        Map<String, Object> usersPath = (Map<String, Object>) paths.get("/api/users");
        assertTrue(usersPath.containsKey("get"));

        @SuppressWarnings("unchecked")
        Map<String, Object> getOp = (Map<String, Object>) usersPath.get("get");
        assertEquals("List all users", getOp.get("summary"));
        assertNotNull(getOp.get("parameters"));
    }

    @Test
    void testExportOpenApi31() throws IOException {
        ApiProject project = buildSampleProject();
        File output = tempDir.resolve("openapi31.yaml").toFile();

        OpenApiExporter exporter = new OpenApiExporter(OpenApiExporter.OpenApiVersion.V3_1);
        exporter.export(project, output);

        Yaml yaml = new Yaml();
        @SuppressWarnings("unchecked")
        Map<String, Object> spec = yaml.load(Files.readString(output.toPath()));
        assertEquals("3.1.0", spec.get("openapi"));
    }

    @Test
    void testExportSwagger20() throws IOException {
        ApiProject project = buildSampleProject();
        File output = tempDir.resolve("swagger2.json").toFile();

        OpenApiExporter exporter = new OpenApiExporter(OpenApiExporter.OpenApiVersion.SWAGGER_2);
        assertEquals("json", exporter.getFileExtension());
        exporter.export(project, output);

        String content = Files.readString(output.toPath());
        assertTrue(content.contains("\"swagger\": \"2.0\""));
        assertTrue(content.contains("/api/users"));
    }

    @Test
    void exportsSwagger20AsYaml() throws IOException {
        ApiProject project = buildSampleProject();
        WebApiInfo api = project.getGroups().get(0).getApis().get(0);
        FieldInfo userId = new FieldInfo();
        userId.setName("id");
        userId.setType("Long");
        FieldInfo userName = new FieldInfo();
        userName.setName("name");
        userName.setType("String");
        api.setReturnTypeFields(List.of(userId, userName));

        File output = tempDir.resolve("swagger2.yml").toFile();

        OpenApiExporter exporter = new OpenApiExporter(OpenApiExporter.OpenApiVersion.SWAGGER_2_YAML);
        assertEquals("Swagger 2.0 (YAML)", exporter.getFormatName());
        assertEquals("yml", exporter.getFileExtension());
        exporter.export(project, output);

        Map<String, Object> spec = new Yaml().load(Files.readString(output.toPath()));
        assertEquals("2.0", spec.get("swagger"));
        assertTrue(map(spec.get("paths")).containsKey("/api/users"));
        Map<String, Object> definitions = map(spec.get("definitions"));
        assertTrue(definitions.containsKey("User"));
        Map<String, Object> paths = map(spec.get("paths"));
        Map<String, Object> operation = map(map(paths.get("/api/users")).get("get"));
        Map<String, Object> response = map(map(operation.get("responses")).get("200"));
        assertEquals("#/definitions/User", map(map(response.get("schema")).get("items")).get("$ref"));
    }

    @Test
    void registersSwagger20YamlExporter() {
        ApiExporter exporter = ApiExporterRegistry.getInstance()
                .getExporter("Swagger 2.0 (YAML)")
                .orElseThrow();

        assertEquals("yml", exporter.getFileExtension());
    }

    @Test
    void exportsSwagger2ComplexTypesAsReusableDefinitions() throws IOException {
        ApiProject project = buildSampleProject();
        WebApiInfo api = project.getGroups().get(0).getApis().get(0);
        api.setReturnType("User");

        FieldInfo userId = new FieldInfo();
        userId.setName("id");
        userId.setType("Long");
        FieldInfo userName = new FieldInfo();
        userName.setName("name");
        userName.setType("String");
        FieldInfo roles = new FieldInfo();
        roles.setName("roles");
        roles.setType("List<UserRole>");
        FieldInfo roleName = new FieldInfo();
        roleName.setName("name");
        roleName.setType("String");
        roles.setChildren(List.of(roleName));
        api.setReturnTypeFields(List.of(userId, userName, roles));

        ApiParam request = new ApiParam();
        request.setName("body");
        request.setDataType("UserCreateRequest");
        request.setIn(ParamLocation.BODY);
        request.setRequired(true);
        FieldInfo username = new FieldInfo();
        username.setName("username");
        username.setType("String");
        request.setFields(List.of(username));
        api.addParam(request);

        File output = tempDir.resolve("swagger2-definitions.json").toFile();
        new OpenApiExporter(OpenApiExporter.OpenApiVersion.SWAGGER_2).export(project, output);

        @SuppressWarnings("unchecked")
        Map<String, Object> spec = new Yaml().load(Files.readString(output.toPath()));
        Map<String, Object> definitions = map(spec.get("definitions"));
        assertTrue(definitions.containsKey("User"));
        assertTrue(definitions.containsKey("UserCreateRequest"));

        Map<String, Object> paths = map(spec.get("paths"));
        Map<String, Object> operation = map(map(paths.get("/api/users")).get("get"));
        Map<String, Object> parameters = ((List<Map<String, Object>>) operation.get("parameters")).stream()
                .filter(parameter -> "body".equals(parameter.get("in")))
                .findFirst()
                .orElseThrow();
        assertEquals("#/definitions/UserCreateRequest", map(parameters.get("schema")).get("$ref"));

        Map<String, Object> responses = map(operation.get("responses"));
        assertEquals("#/definitions/User", map(map(responses.get("200")).get("schema")).get("$ref"));
        assertTrue(map(map(definitions.get("User")).get("properties")).containsKey("name"));
        assertTrue(definitions.containsKey("UserRole"));
        Map<String, Object> rolesSchema = map(map(map(definitions.get("User")).get("properties")).get("roles"));
        assertEquals("#/definitions/UserRole", map(rolesSchema.get("items")).get("$ref"));
    }

    @Test
    void exportsNestedCollectionFieldAsArraySchema() throws IOException {
        ApiProject project = buildSampleProject();
        WebApiInfo api = project.getGroups().get(0).getApis().get(0);
        api.setReturnType("ApiResult<List<User>>");

        FieldInfo id = new FieldInfo();
        id.setName("id");
        id.setType("Long");
        FieldInfo data = new FieldInfo();
        data.setName("data");
        data.setType("List<User>");
        data.setChildren(List.of(id));
        FieldInfo code = new FieldInfo();
        code.setName("code");
        code.setType("Integer");
        api.setReturnTypeFields(List.of(code, data));

        File output = tempDir.resolve("nested-openapi.yaml").toFile();
        new OpenApiExporter(OpenApiExporter.OpenApiVersion.V3_0).export(project, output);

        @SuppressWarnings("unchecked")
        Map<String, Object> spec = new Yaml().load(Files.readString(output.toPath()));
        Map<String, Object> paths = map(spec.get("paths"));
        Map<String, Object> operation = map(map(paths.get("/api/users")).get("get"));
        Map<String, Object> response = map(map(operation.get("responses")).get("200"));
        Map<String, Object> content = map(response.get("content"));
        Map<String, Object> schema = map(map(content.get("application/json")).get("schema"));
        Map<String, Object> dataSchema = map(map(schema.get("properties")).get("data"));

        assertEquals("array", dataSchema.get("type"));
        assertTrue(map(map(dataSchema.get("items")).get("properties")).containsKey("id"));
    }

    private ApiProject buildSampleProject() {
        ApiProject project = new ApiProject();
        project.setProjectName("Test Project");
        project.setVersion("1.0.0");
        project.setDescription("A test project");

        ApiGroup group = new ApiGroup();
        group.setName("UserController");
        group.setBasePath("/api/users");
        group.setControllerClass("com.example.UserController");

        // GET /api/users
        WebApiInfo getAll = new WebApiInfo();
        getAll.setMethod("GET");
        getAll.setPath("/api/users");
        getAll.setSummary("List all users");
        getAll.setReturnType("List<User>");
        getAll.setMethodName("listUsers");
        getAll.setControllerClass("com.example.UserController");
        getAll.setProduces(List.of("application/json"));

        ApiParam pageParam = new ApiParam();
        pageParam.setName("page");
        pageParam.setDataType("Integer");
        pageParam.setIn(ParamLocation.QUERY);
        pageParam.setDefaultValue("0");
        getAll.addParam(pageParam);

        group.addApi(getAll);

        // GET /api/users/{id}
        WebApiInfo getOne = new WebApiInfo();
        getOne.setMethod("GET");
        getOne.setPath("/api/users/{id}");
        getOne.setSummary("Get user by ID");
        getOne.setReturnType("User");
        getOne.setMethodName("getUser");

        ApiParam idParam = new ApiParam();
        idParam.setName("id");
        idParam.setDataType("Long");
        idParam.setIn(ParamLocation.PATH);
        idParam.setRequired(true);
        getOne.addParam(idParam);

        group.addApi(getOne);

        project.addGroup(group);
        return project;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }
}
