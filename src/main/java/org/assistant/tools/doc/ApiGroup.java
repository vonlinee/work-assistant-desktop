package org.assistant.tools.doc;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * A group of related API endpoints, typically corresponding to one controller
 * class.
 */
@Getter
@Setter
public class ApiGroup {

	/**
	 * Group name (usually the controller class simple name)
	 */
	private String name;

	/**
	 * Display name from Swagger/OpenAPI metadata, falling back to {@link #name}.
	 */
	private String displayName;

	/**
	 * Group description (from Javadoc)
	 */
	private String description;

	/**
	 * Base path shared by all endpoints in this group (e.g.
	 * class-level @RequestMapping)
	 */
	private String basePath;

	/**
	 * Full qualified class name of the controller
	 */
	private String controllerClass;

	/**
	 * Project-relative path of the source file declaring this API group.
	 */
	private String sourceFile;

	/**
	 * Endpoints in this group
	 */
	private List<WebApiInfo> apis = new ArrayList<>();

	public String getDisplayName() {
		return displayName == null || displayName.isBlank() ? name : displayName;
	}

	public void addApi(WebApiInfo api) {
		this.apis.add(api);
	}
}
