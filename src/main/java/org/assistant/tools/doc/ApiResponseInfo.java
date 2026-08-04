package org.assistant.tools.doc;

import java.util.ArrayList;
import java.util.List;

/**
 * Describes one documented HTTP response for an API endpoint.
 */
public class ApiResponseInfo {

    private String statusCode;
    private String description;
    private String dataType;
    private List<String> mediaTypes = new ArrayList<>();
    private List<ApiHeader> headers = new ArrayList<>();
    private List<FieldInfo> fields = new ArrayList<>();

    public String getStatusCode() {
        return statusCode;
    }

    public void setStatusCode(String statusCode) {
        this.statusCode = statusCode;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getDataType() {
        return dataType;
    }

    public void setDataType(String dataType) {
        this.dataType = dataType;
    }

    public List<String> getMediaTypes() {
        return mediaTypes;
    }

    public void setMediaTypes(List<String> mediaTypes) {
        this.mediaTypes = mediaTypes == null ? new ArrayList<>() : new ArrayList<>(mediaTypes);
    }

    public List<ApiHeader> getHeaders() {
        return headers;
    }

    public void setHeaders(List<ApiHeader> headers) {
        this.headers = headers == null ? new ArrayList<>() : new ArrayList<>(headers);
    }

    public void addHeader(ApiHeader header) {
        headers.add(header);
    }

    public List<FieldInfo> getFields() {
        return fields;
    }

    public void setFields(List<FieldInfo> fields) {
        this.fields = fields == null ? new ArrayList<>() : fields;
    }
}
