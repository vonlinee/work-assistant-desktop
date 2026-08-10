package org.assistant.tools;

import javax.swing.*;

public interface ToolProvider {

	String getLabel();

	JComponent getView();

	default String getMenuPath() {
		return "Tools";
	}

	default Icon getIcon() {
		return null;
	}

	default int getOrder() {
		return Integer.MIN_VALUE;
	}
}
