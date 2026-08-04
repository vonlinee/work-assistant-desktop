package org.assistant.tools.doc.export;

import org.assistant.tools.doc.*;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/**
 * Exports API definitions to a plain YAML file (not OpenAPI spec).
 */
public class YamlExporter implements ApiExporter {

    @Override
    public String getFormatName() {
        return "YAML";
    }

    @Override
    public String getFileExtension() {
        return "yaml";
    }

    @Override
    public void export(ApiProject project, File output) throws IOException {
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setPrettyFlow(true);
        opts.setAllowUnicode(true);
        Yaml yaml = new Yaml(opts);

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("projectName", project.getProjectName());
        root.put("version", project.getVersion());
        root.put("description", project.getDescription());
        root.put("basePath", project.getBasePath());

        List<Map<String, Object>> groupList = new ArrayList<>();
        for (ApiGroup group : project.getGroups()) {
            Map<String, Object> gMap = new LinkedHashMap<>();
            gMap.put("name", group.getName());
            gMap.put("basePath", group.getBasePath());
            gMap.put("description", group.getDescription());
            gMap.put("controllerClass", group.getControllerClass());
            gMap.put("sourceFile", group.getSourceFile());

            List<Map<String, Object>> apiList = new ArrayList<>();
            for (WebApiInfo api : group.getApis()) {
                apiList.add(apiToMap(api));
            }
            gMap.put("apis", apiList);
            groupList.add(gMap);
        }
        root.put("groups", groupList);

        String yamlStr = yaml.dump(root);
        Files.writeString(output.toPath(), yamlStr, StandardCharsets.UTF_8);
    }

    private Map<String, Object> apiToMap(WebApiInfo api) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("method", api.getMethod());
        map.put("path", api.getPath());
        map.put("summary", api.getSummary());
        map.put("description", api.getDescription());
        map.put("returnType", api.getReturnType());
        map.put("deprecated", api.isDeprecated());
        if (!api.getConsumes().isEmpty())
            map.put("consumes", api.getConsumes());
        if (!api.getProduces().isEmpty())
            map.put("produces", api.getProduces());

        if (!api.getParams().isEmpty()) {
            List<Map<String, Object>> params = new ArrayList<>();
            for (ApiParam p : api.getParams()) {
                Map<String, Object> pm = new LinkedHashMap<>();
                pm.put("name", p.getName());
                pm.put("dataType", p.getDataType());
                pm.put("in", p.getIn() != null ? p.getIn().name().toLowerCase() : "query");
                pm.put("required", p.isRequired());
                if (p.getDefaultValue() != null)
                    pm.put("defaultValue", p.getDefaultValue());
                if (p.getDescription() != null && !p.getDescription().isEmpty())
                    pm.put("description", p.getDescription());
                if (p.getExample() != null)
                    pm.put("example", p.getExample());
                if (p.hasFields())
                    pm.put("fields", fieldsToList(p.getFields()));
                params.add(pm);
            }
            map.put("params", params);
        }
        if (api.getReturnTypeFields() != null && !api.getReturnTypeFields().isEmpty()) {
            map.put("returnTypeFields", fieldsToList(api.getReturnTypeFields()));
        }
        if (!api.getResponses().isEmpty()) {
            List<Map<String, Object>> responses = new ArrayList<>();
            for (ApiResponseInfo response : api.getResponses()) {
                Map<String, Object> rm = new LinkedHashMap<>();
                rm.put("statusCode", response.getStatusCode());
                rm.put("description", response.getDescription());
                rm.put("dataType", response.getDataType());
                if (!response.getMediaTypes().isEmpty())
                    rm.put("mediaTypes", response.getMediaTypes());
                if (!response.getHeaders().isEmpty()) {
                    List<Map<String, Object>> headers = new ArrayList<>();
                    for (ApiHeader header : response.getHeaders()) {
                        Map<String, Object> hm = new LinkedHashMap<>();
                        hm.put("name", header.getName());
                        hm.put("dataType", header.getDataType());
                        hm.put("required", header.isRequired());
                        if (header.getDescription() != null)
                            hm.put("description", header.getDescription());
                        if (header.getExample() != null)
                            hm.put("example", header.getExample());
                        headers.add(hm);
                    }
                    rm.put("headers", headers);
                }
                if (!response.getFields().isEmpty())
                    rm.put("fields", fieldsToList(response.getFields()));
                responses.add(rm);
            }
            map.put("responses", responses);
        }
        return map;
    }

    private List<Map<String, Object>> fieldsToList(List<FieldInfo> fields) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (FieldInfo field : fields) {
            Map<String, Object> fm = new LinkedHashMap<>();
            fm.put("name", field.getName());
            fm.put("type", field.getType());
            fm.put("required", field.isRequired());
            if (field.getDescription() != null)
                fm.put("description", field.getDescription());
            if (field.getComment() != null)
                fm.put("comment", field.getComment());
            if (field.getExample() != null)
                fm.put("example", field.getExample());
            if (field.getDefaultValue() != null)
                fm.put("defaultValue", field.getDefaultValue());
            if (field.hasChildren())
                fm.put("children", fieldsToList(field.getChildren()));
            result.add(fm);
        }
        return result;
    }
}
