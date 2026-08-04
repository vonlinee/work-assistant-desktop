package org.assistant.tools.doc.export;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.assistant.tools.doc.*;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/**
 * Exports API definitions to OpenAPI specification format.
 * <p>
 * Supports multiple OpenAPI versions:
 * <ul>
 * <li>{@link OpenApiVersion#V3_0} — OpenAPI 3.0.3</li>
 * <li>{@link OpenApiVersion#V3_1} — OpenAPI 3.1.0</li>
 * <li>{@link OpenApiVersion#SWAGGER_2} — Swagger 2.0</li>
 * </ul>
 * Output format is YAML for OpenAPI 3.x and JSON for Swagger 2.0.
 * </p>
 */
public class OpenApiExporter implements ApiExporter {

    public enum OpenApiVersion {
        V3_0("OpenAPI 3.0", "yaml", "3.0.3"),
        V3_1("OpenAPI 3.1", "yaml", "3.1.0"),
        SWAGGER_2("Swagger 2.0", "json", "2.0");

        final String displayName;
        final String extension;
        final String specVersion;

        OpenApiVersion(String displayName, String extension, String specVersion) {
            this.displayName = displayName;
            this.extension = extension;
            this.specVersion = specVersion;
        }
    }

    private final OpenApiVersion version;

    public OpenApiExporter(OpenApiVersion version) {
        this.version = version;
    }

    @Override
    public String getFormatName() {
        return version.displayName;
    }

    @Override
    public String getFileExtension() {
        return version.extension;
    }

    @Override
    public void export(ApiProject project, File output) throws IOException {
        if (version == OpenApiVersion.SWAGGER_2) {
            exportSwagger2(project, output);
        } else {
            exportOpenApi3(project, output);
        }
    }

    // --- OpenAPI 3.x ---

    private void exportOpenApi3(ApiProject project, File output) throws IOException {
        Map<String, Object> spec = new LinkedHashMap<>();
        spec.put("openapi", version.specVersion);

        // Info
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("title", project.getProjectName() != null ? project.getProjectName() : "API");
        info.put("version", project.getVersion() != null ? project.getVersion() : "1.0.0");
        if (project.getDescription() != null) {
            info.put("description", project.getDescription());
        }
        spec.put("info", info);

        // Servers
        if (project.getBasePath() != null && !project.getBasePath().isEmpty()) {
            List<Map<String, Object>> servers = new ArrayList<>();
            Map<String, Object> server = new LinkedHashMap<>();
            server.put("url", project.getBasePath());
            servers.add(server);
            spec.put("servers", servers);
        }

        // Tags
        List<Map<String, String>> tags = new ArrayList<>();
        for (ApiGroup group : project.getGroups()) {
            Map<String, String> tag = new LinkedHashMap<>();
            tag.put("name", group.getName());
            if (group.getDescription() != null && !group.getDescription().isEmpty()) {
                tag.put("description", group.getDescription());
            }
            tags.add(tag);
        }
        if (!tags.isEmpty()) {
            spec.put("tags", tags);
        }

        // Paths
        Map<String, Object> paths = new LinkedHashMap<>();
        for (ApiGroup group : project.getGroups()) {
            for (WebApiInfo api : group.getApis()) {
                String path = api.getPath() != null ? api.getPath() : "/";
                paths.computeIfAbsent(path, k -> new LinkedHashMap<>());
                @SuppressWarnings("unchecked")
                Map<String, Object> pathItem = (Map<String, Object>) paths.get(path);

                Map<String, Object> operation = buildOpenApi3Operation(api, group.getName());
                pathItem.put(api.getMethod().toLowerCase(), operation);
            }
        }
        spec.put("paths", paths);

        // Write as YAML
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setPrettyFlow(true);
        opts.setAllowUnicode(true);
        Yaml yaml = new Yaml(opts);
        String yamlStr = yaml.dump(spec);
        Files.writeString(output.toPath(), yamlStr, StandardCharsets.UTF_8);
    }

    private Map<String, Object> buildOpenApi3Operation(WebApiInfo api, String tag) {
        Map<String, Object> op = new LinkedHashMap<>();

        if (api.getSummary() != null)
            op.put("summary", api.getSummary());
        if (api.getDescription() != null)
            op.put("description", api.getDescription());
        op.put("tags", List.of(tag));
        if (api.isDeprecated())
            op.put("deprecated", true);
        if (api.getMethodName() != null)
            op.put("operationId", api.getMethodName());

        // Parameters (non-body)
        List<Map<String, Object>> parameters = new ArrayList<>();
        Map<String, Object> requestBody = null;

        for (ApiParam param : api.getParams()) {
            if (param.getIn() == ParamLocation.BODY) {
                // OpenAPI 3.x uses requestBody
                requestBody = new LinkedHashMap<>();
                Map<String, Object> content = new LinkedHashMap<>();
                List<String> mediaTypes = api.getConsumes().isEmpty()
                        ? List.of("application/json") : api.getConsumes();
                Map<String, Object> schema = buildSchema(param.getDataType(), param.getFields());
                for (String mediaType : mediaTypes) {
                    Map<String, Object> mediaContent = new LinkedHashMap<>();
                    mediaContent.put("schema", schema);
                    content.put(mediaType, mediaContent);
                }
                requestBody.put("content", content);
                if (param.isRequired())
                    requestBody.put("required", true);
            } else if (param.getIn() != null) {
                Map<String, Object> p = new LinkedHashMap<>();
                p.put("name", param.getName());
                p.put("in", param.getIn().name().toLowerCase());
                if (param.isRequired())
                    p.put("required", true);
                if (param.getDescription() != null && !param.getDescription().isEmpty()) {
                    p.put("description", param.getDescription());
                }
                Map<String, Object> schema = new LinkedHashMap<>();
                schema.put("type", javaTypeToOpenApiType(param.getDataType()));
                p.put("schema", schema);
                if (param.getDefaultValue() != null) {
                    schema.put("default", param.getDefaultValue());
                }
                if (param.getExample() != null) {
                    p.put("example", param.getExample());
                }
                parameters.add(p);
            }
        }

        if (!parameters.isEmpty())
            op.put("parameters", parameters);
        if (requestBody != null)
            op.put("requestBody", requestBody);

        // Responses
        op.put("responses", buildOpenApi3Responses(api));

        return op;
    }

    // --- Swagger 2.0 ---

    private void exportSwagger2(ApiProject project, File output) throws IOException {
        Map<String, Object> spec = new LinkedHashMap<>();
        spec.put("swagger", "2.0");

        Map<String, Object> info = new LinkedHashMap<>();
        info.put("title", project.getProjectName() != null ? project.getProjectName() : "API");
        info.put("version", project.getVersion() != null ? project.getVersion() : "1.0.0");
        if (project.getDescription() != null)
            info.put("description", project.getDescription());
        spec.put("info", info);

        if (project.getBasePath() != null) {
            spec.put("basePath", project.getBasePath());
        }

        // Tags
        List<Map<String, String>> tags = new ArrayList<>();
        for (ApiGroup group : project.getGroups()) {
            Map<String, String> tag = new LinkedHashMap<>();
            tag.put("name", group.getName());
            if (group.getDescription() != null)
                tag.put("description", group.getDescription());
            tags.add(tag);
        }
        if (!tags.isEmpty())
            spec.put("tags", tags);

        // Paths
        Map<String, Object> paths = new LinkedHashMap<>();
        for (ApiGroup group : project.getGroups()) {
            for (WebApiInfo api : group.getApis()) {
                String path = api.getPath() != null ? api.getPath() : "/";
                paths.computeIfAbsent(path, k -> new LinkedHashMap<>());
                @SuppressWarnings("unchecked")
                Map<String, Object> pathItem = (Map<String, Object>) paths.get(path);

                Map<String, Object> operation = buildSwagger2Operation(api, group.getName());
                pathItem.put(api.getMethod().toLowerCase(), operation);
            }
        }
        spec.put("paths", paths);

        // Write as JSON
        Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
        Files.writeString(output.toPath(), gson.toJson(spec), StandardCharsets.UTF_8);
    }

    private Map<String, Object> buildSwagger2Operation(WebApiInfo api, String tag) {
        Map<String, Object> op = new LinkedHashMap<>();

        if (api.getSummary() != null)
            op.put("summary", api.getSummary());
        if (api.getDescription() != null)
            op.put("description", api.getDescription());
        op.put("tags", List.of(tag));
        if (api.isDeprecated())
            op.put("deprecated", true);
        if (api.getMethodName() != null)
            op.put("operationId", api.getMethodName());
        if (!api.getConsumes().isEmpty())
            op.put("consumes", api.getConsumes());
        List<String> producedMediaTypes = getProducedMediaTypes(api);
        if (!producedMediaTypes.isEmpty())
            op.put("produces", producedMediaTypes);

        // Parameters (Swagger 2.0 uses parameters for body too)
        List<Map<String, Object>> parameters = new ArrayList<>();
        for (ApiParam param : api.getParams()) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("name", param.getName());
            String inVal = param.getIn() != null ? param.getIn().name().toLowerCase() : "query";
            p.put("in", inVal);
            if (param.isRequired())
                p.put("required", true);
            if (param.getDescription() != null && !param.getDescription().isEmpty()) {
                p.put("description", param.getDescription());
            }

            if ("body".equals(inVal)) {
                p.put("schema", buildSchema(param.getDataType(), param.getFields()));
            } else {
                p.put("type", javaTypeToOpenApiType(param.getDataType()));
                if (param.getDefaultValue() != null)
                    p.put("default", param.getDefaultValue());
                if (param.getExample() != null)
                    p.put("x-example", param.getExample());
            }

            parameters.add(p);
        }
        if (!parameters.isEmpty())
            op.put("parameters", parameters);

        // Responses
        op.put("responses", buildSwagger2Responses(api));

        return op;
    }

    // --- Type mapping ---

    private String javaTypeToOpenApiType(String javaType) {
        String frontendType = TypeConverter.toFrontendType(javaType);
        // Map any OpenApi specific mapping if needed, else return frontendType
        return frontendType;
    }

    private Map<String, Object> buildOpenApi3Responses(WebApiInfo api) {
        Map<String, Object> responses = new LinkedHashMap<>();
        if (api.getResponses().isEmpty()) {
            responses.put("200", buildOpenApi3Response("Successful operation", api.getReturnType(),
                    api.getProduces(), List.of(), api.getReturnTypeFields()));
            return responses;
        }

        for (ApiResponseInfo response : api.getResponses()) {
            String statusCode = valueOrDefault(response.getStatusCode(), "default");
            List<String> mediaTypes = response.getMediaTypes().isEmpty()
                    ? api.getProduces() : response.getMediaTypes();
            responses.put(statusCode, buildOpenApi3Response(
                    valueOrDefault(response.getDescription(), "Response " + statusCode),
                    response.getDataType(), mediaTypes, response.getHeaders(), response.getFields()));
        }
        return responses;
    }

    private Map<String, Object> buildOpenApi3Response(String description, String dataType, List<String> mediaTypes,
            List<ApiHeader> headers, List<FieldInfo> fields) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("description", description);

        if (headers != null && !headers.isEmpty()) {
            Map<String, Object> headerMap = new LinkedHashMap<>();
            for (ApiHeader header : headers) {
                Map<String, Object> hm = new LinkedHashMap<>();
                if (header.getDescription() != null)
                    hm.put("description", header.getDescription());
                if (header.isRequired())
                    hm.put("required", true);
                hm.put("schema", Map.of("type", javaTypeToOpenApiType(header.getDataType())));
                if (header.getExample() != null)
                    hm.put("example", header.getExample());
                headerMap.put(header.getName(), hm);
            }
            response.put("headers", headerMap);
        }

        if (hasResponseBody(dataType, fields)) {
            Map<String, Object> content = new LinkedHashMap<>();
            List<String> resolvedMediaTypes = mediaTypes == null || mediaTypes.isEmpty()
                    ? List.of("application/json") : mediaTypes;
            Map<String, Object> schema = buildSchema(dataType, fields);
            for (String mediaType : resolvedMediaTypes) {
                content.put(mediaType, Map.of("schema", schema));
            }
            response.put("content", content);
        }
        return response;
    }

    private Map<String, Object> buildSwagger2Responses(WebApiInfo api) {
        Map<String, Object> responses = new LinkedHashMap<>();
        if (api.getResponses().isEmpty()) {
            responses.put("200", buildSwagger2Response("Successful operation", api.getReturnType(),
                    List.of(), api.getReturnTypeFields()));
            return responses;
        }

        for (ApiResponseInfo response : api.getResponses()) {
            String statusCode = valueOrDefault(response.getStatusCode(), "default");
            responses.put(statusCode, buildSwagger2Response(
                    valueOrDefault(response.getDescription(), "Response " + statusCode),
                    response.getDataType(), response.getHeaders(), response.getFields()));
        }
        return responses;
    }

    private Map<String, Object> buildSwagger2Response(String description, String dataType,
            List<ApiHeader> headers, List<FieldInfo> fields) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("description", description);
        if (hasResponseBody(dataType, fields))
            response.put("schema", buildSchema(dataType, fields));

        if (headers != null && !headers.isEmpty()) {
            Map<String, Object> headerMap = new LinkedHashMap<>();
            for (ApiHeader header : headers) {
                Map<String, Object> hm = new LinkedHashMap<>();
                hm.put("type", javaTypeToOpenApiType(header.getDataType()));
                if (header.getDescription() != null)
                    hm.put("description", header.getDescription());
                if (header.isRequired())
                    hm.put("x-required", true);
                if (header.getExample() != null)
                    hm.put("x-example", header.getExample());
                headerMap.put(header.getName(), hm);
            }
            response.put("headers", headerMap);
        }
        return response;
    }

    private boolean hasResponseBody(String dataType, List<FieldInfo> fields) {
        return fields != null && !fields.isEmpty()
                || dataType != null && !dataType.isBlank() && !"void".equalsIgnoreCase(dataType);
    }

    private Map<String, Object> buildSchema(String dataType, List<FieldInfo> fields) {
        Map<String, Object> fieldSchema = fields != null && !fields.isEmpty()
                ? buildSchemaFromFields(fields) : null;
        if ("array".equals(javaTypeToOpenApiType(dataType))) {
            Map<String, Object> schema = new LinkedHashMap<>();
            schema.put("type", "array");
            schema.put("items", fieldSchema != null ? fieldSchema : Map.of("type", "object"));
            return schema;
        }
        if (fieldSchema != null)
            return fieldSchema;
        return new LinkedHashMap<>(Map.of("type", javaTypeToOpenApiType(dataType)));
    }

    private String valueOrDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private List<String> getProducedMediaTypes(WebApiInfo api) {
        LinkedHashSet<String> mediaTypes = new LinkedHashSet<>(api.getProduces());
        for (ApiResponseInfo response : api.getResponses()) {
            mediaTypes.addAll(response.getMediaTypes());
        }
        return new ArrayList<>(mediaTypes);
    }

    /**
     * Build an OpenAPI schema object from resolved FieldInfo.
     * Generates properties, required arrays, and nested schemas recursively.
     */
    private Map<String, Object> buildSchemaFromFields(List<FieldInfo> fields) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");

        Map<String, Object> properties = new LinkedHashMap<>();
        List<String> required = new ArrayList<>();

        for (FieldInfo field : fields) {
            Map<String, Object> prop = new LinkedHashMap<>();
            if (field.hasChildren()) {
                prop = buildSchema(field.getType(), field.getChildren());
            } else {
                prop.put("type", javaTypeToOpenApiType(field.getType()));
            }
            if (field.getDescription() != null && !field.getDescription().isEmpty()) {
                prop.put("description", field.getDescription());
            }
            if (field.getExample() != null && !field.getExample().isEmpty()) {
                prop.put("example", field.getExample());
            }
            if (field.getDefaultValue() != null && !field.getDefaultValue().isEmpty()) {
                prop.put("default", field.getDefaultValue());
            }
            if (field.isRequired()) {
                required.add(field.getName());
            }
            properties.put(field.getName(), prop);
        }

        schema.put("properties", properties);
        if (!required.isEmpty()) {
            schema.put("required", required);
        }
        return schema;
    }
}
