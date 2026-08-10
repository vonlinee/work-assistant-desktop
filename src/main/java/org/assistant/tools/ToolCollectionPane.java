package org.assistant.tools;

import org.reflections.Reflections;
import org.springframework.beans.BeanUtils;
import org.assistant.ui.controls.WorkspaceLayoutPane;

import java.util.Set;

public class ToolCollectionPane extends WorkspaceLayoutPane {

	public ToolCollectionPane() {
		Reflections reflections = new Reflections(getClass().getPackageName());
		Set<Class<? extends ToolProvider>> toolProviderTypes = reflections.getSubTypesOf(ToolProvider.class);
		for (Class<? extends ToolProvider> toolProviderType : toolProviderTypes) {
			try {
				ToolProvider provider = BeanUtils.instantiateClass(toolProviderType);
				addTool(provider);
			} catch (Exception e) {
				System.err.println("Failed to load tool provider: " + toolProviderType.getName());
				e.printStackTrace();
			}
		}
	}

	public void addTool(ToolProvider provider) {
		String pageId = provider.getClass().getName();
		addPage(new Page(
				pageId,
				provider.getLabel(),
				resolveMenuPath(provider),
				provider.getIcon(),
				provider.getView(),
				provider.getOrder()));
	}

	private String resolveMenuPath(ToolProvider provider) {
		if (provider.getMenuPath() != null && !provider.getMenuPath().isBlank()
				&& !"Tools".equals(provider.getMenuPath())) {
			return provider.getMenuPath();
		}

		String packageName = provider.getClass().getPackageName();
		if (packageName.contains(".doc")) {
			return "Documentation";
		}
		if (packageName.contains(".datasource") || packageName.contains(".driver")
				|| packageName.contains(".db")) {
			return "Data Sources";
		}
		if (packageName.contains(".sql")) {
			return "SQL";
		}
		if (packageName.contains(".text") || packageName.contains(".html")
				|| packageName.contains(".json") || packageName.contains(".excel")) {
			return "Data & Text";
		}
		if (packageName.contains(".mybatis") || packageName.contains(".javabean")
				|| packageName.contains(".maven") || packageName.contains(".crud")) {
			return "Development";
		}
		if (packageName.contains(".prompt")) {
			return "Productivity";
		}
		if (packageName.contains(".fileannotate")) {
			return "File Tools";
		}
		return "Tools";
	}
}
