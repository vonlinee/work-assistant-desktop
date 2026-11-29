package org.assistant.tools.doc;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Describes one documented HTTP response for an API endpoint.
 */
@Setter
@Getter
public class ApiResponseInfo {

	private String statusCode;
	private String description;
	private String dataType;
	private List<String> mediaTypes = new ArrayList<>();
	private List<ApiHeader> headers = new ArrayList<>();
	private List<FieldInfo> fields = new ArrayList<>();

	public void setMediaTypes(List<String> mediaTypes) {
		this.mediaTypes = mediaTypes == null ? new ArrayList<>() : new ArrayList<>(mediaTypes);
	}

	public void setHeaders(List<ApiHeader> headers) {
		this.headers = headers == null ? new ArrayList<>() : new ArrayList<>(headers);
	}

	public void addHeader(ApiHeader header) {
		headers.add(header);
	}

	public void setFields(List<FieldInfo> fields) {
		this.fields = fields == null ? new ArrayList<>() : fields;
	}
}
