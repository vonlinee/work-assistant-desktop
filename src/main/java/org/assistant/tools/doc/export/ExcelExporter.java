package org.assistant.tools.doc.export;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.write.style.column.LongestMatchColumnWidthStyleStrategy;
import org.assistant.tools.doc.*;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Exports API definitions to an Excel (.xlsx) file using EasyExcel.
 * <p>
 * Each controller group gets its own sheet. Parameters are expanded
 * to individual rows, and complex type fields are rendered as nested
 * sub-rows with indentation.
 * </p>
 */
public class ExcelExporter implements ApiExporter {

    private final ExportMessages msg = ExportMessages.getInstance();

    @Override
    public String getFormatName() {
        return "Excel";
    }

    @Override
    public String getFileExtension() {
        return "xlsx";
    }

    @Override
    public void export(ApiProject project, File output) throws IOException {
        List<List<String>> headers = new ArrayList<>();
        headers.add(List.of(msg.headerMethod()));
        headers.add(List.of(msg.headerPath()));
        headers.add(List.of(msg.headerSummary()));
        headers.add(List.of(msg.headerRowType()));
        headers.add(List.of(msg.headerField()));
        headers.add(List.of(msg.headerLocation()));
        headers.add(List.of(msg.headerStatusCode()));
        headers.add(List.of(msg.headerMediaType()));
        headers.add(List.of(msg.headerType()));
        headers.add(List.of(msg.headerRequired()));
        headers.add(List.of(msg.headerExample()));
        headers.add(List.of(msg.headerDefault()));
        headers.add(List.of(msg.headerDescription()));

        if (project.getGroups().isEmpty()) {
            return;
        }

        var writer = EasyExcel.write(output)
                .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                .head(headers)
                .needHead(true)
                .build();

        try {
            int sheetNo = 0;
            for (ApiGroup group : project.getGroups()) {
                List<List<Object>> rows = new ArrayList<>();

                for (WebApiInfo api : group.getApis()) {
                    // Endpoint header row
                    List<Object> headerRow = new ArrayList<>();
                    headerRow.add(api.getMethod());
                    headerRow.add(api.getPath());
                    headerRow.add(api.getSummary() != null ? api.getSummary() : "");
                    headerRow.add(msg.rowEndpoint());
                    headerRow.add(""); // Field
                    headerRow.add(""); // Location
                    headerRow.add(""); // Status
                    headerRow.add(formatEndpointMediaTypes(api));
                    headerRow.add(api.getFrontendReturnType() != null && !"object".equals(api.getFrontendReturnType())
                            && !"void".equalsIgnoreCase(api.getReturnType()) ? api.getFrontendReturnType() : "");
                    headerRow.add(api.isDeprecated() ? msg.deprecated() : "");
                    headerRow.add(""); // Example
                    headerRow.add(""); // Default
                    headerRow.add(api.getDescription() != null ? api.getDescription() : "");
                    rows.add(headerRow);

                    // Parameter rows
                    for (ApiParam param : api.getParams()) {
                        rows.add(buildParamRow(param));

                        // Nested field rows for complex types
                        if (param.hasFields()) {
                            addFieldRows(rows, param.getFields(), 1, msg.rowRequestField(),
                                    param.getIn() != null ? param.getIn().name().toLowerCase() : "", "", "");
                        }
                    }

                    addResponseRows(rows, api);

                    // Blank separator row between endpoints
                    rows.add(List.of("", "", "", "", "", "", "", "", "", "", "", "", ""));
                }

                var sheet = EasyExcel.writerSheet(sheetNo, group.getName()).build();
                writer.write(rows, sheet);
                sheetNo++;
            }
        } finally {
            writer.finish();
        }
    }

    private List<Object> buildParamRow(ApiParam param) {
        List<Object> row = new ArrayList<>();
        row.add(""); // Method (blank — belongs to header row)
        row.add(""); // Path
        row.add(""); // Summary
        row.add(msg.rowRequestParameter());
        row.add("  " + param.getName());
        row.add(param.getIn() != null ? param.getIn().name().toLowerCase() : "");
        row.add(""); // Status
        row.add(""); // Media type
        row.add(param.getFrontendDataType());
        row.add(param.isRequired() ? "✓" : "");
        row.add(param.getExample() != null ? param.getExample() : "");
        row.add(param.getDefaultValue() != null ? param.getDefaultValue() : "");
        row.add(param.getDescription() != null ? param.getDescription() : "");
        return row;
    }

    private void addFieldRows(List<List<Object>> rows, List<FieldInfo> fields, int depth,
            String rowType, String location, String statusCode, String mediaTypes) {
        String indent = "    ".repeat(depth);
        for (FieldInfo field : fields) {
            List<Object> row = new ArrayList<>();
            row.add(""); // Method
            row.add(""); // Path
            row.add(""); // Summary
            row.add(rowType);
            row.add(indent + "▪ " + field.getName());
            row.add(location);
            row.add(statusCode);
            row.add(mediaTypes);
            row.add(field.getFrontendType());
            row.add(field.isRequired() ? "✓" : "");
            row.add(field.getExample() != null ? field.getExample() : "");
            row.add(field.getDefaultValue() != null ? field.getDefaultValue() : "");
            row.add(field.getDescription() != null ? field.getDescription() : "");
            rows.add(row);

            // Recursive children
            if (field.hasChildren()) {
                addFieldRows(rows, field.getChildren(), depth + 1, rowType, location, statusCode, mediaTypes);
            }
        }
    }

    private void addResponseRows(List<List<Object>> rows, WebApiInfo api) {
        if (api.getResponses().isEmpty()) {
            addResponseRow(rows, "200", "Successful operation", api.getReturnType(), api.getProduces(),
                    List.of(), api.getReturnTypeFields());
            return;
        }
        for (ApiResponseInfo response : api.getResponses()) {
            List<String> mediaTypes = response.getMediaTypes().isEmpty()
                    ? api.getProduces() : response.getMediaTypes();
            addResponseRow(rows, response.getStatusCode(), response.getDescription(), response.getDataType(),
                    mediaTypes, response.getHeaders(), response.getFields());
        }
    }

    private void addResponseRow(List<List<Object>> rows, String statusCode, String description, String dataType,
            List<String> mediaTypes, List<ApiHeader> headers, List<FieldInfo> fields) {
        String mediaText = String.join(", ", mediaTypes);
        rows.add(List.of("", "", "", msg.rowResponse(), "", "", value(statusCode), mediaText,
                TypeConverter.toFrontendType(dataType), "", "", "", value(description)));
        for (ApiHeader header : headers) {
            rows.add(List.of("", "", "", msg.rowResponseHeader(), value(header.getName()), "header",
                    value(statusCode), mediaText, TypeConverter.toFrontendType(header.getDataType()),
                    header.isRequired() ? "✓" : "", value(header.getExample()), "", value(header.getDescription())));
        }
        if (fields != null && !fields.isEmpty()) {
            addFieldRows(rows, fields, 1, msg.rowResponseField(), "body", value(statusCode), mediaText);
        }
    }

    private String formatEndpointMediaTypes(WebApiInfo api) {
        List<String> parts = new ArrayList<>();
        if (!api.getConsumes().isEmpty())
            parts.add(msg.requestMediaTypes() + ": " + String.join(", ", api.getConsumes()));
        if (!api.getProduces().isEmpty())
            parts.add(msg.responseMediaTypes() + ": " + String.join(", ", api.getProduces()));
        return String.join("; ", parts);
    }

    private String value(String value) {
        return value != null ? value : "";
    }
}
