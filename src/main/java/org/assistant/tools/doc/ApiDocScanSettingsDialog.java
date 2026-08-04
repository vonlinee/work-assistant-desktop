package org.assistant.tools.doc;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.Arrays;
import java.util.List;

/**
 * Edits global and per-project source scan settings for the API Doc tool.
 */
final class ApiDocScanSettingsDialog {

    private ApiDocScanSettingsDialog() {
    }

    static boolean show(Component parent, ApiDocWorkspaceStore store, String projectPath) {
        ApiDocScanConfig globalConfig = store.getGlobalScanConfig();
        ConfigEditor globalEditor = new ConfigEditor(globalConfig);

        boolean projectAvailable = projectPath != null && !projectPath.isBlank();
        boolean hasProjectConfig = projectAvailable && store.hasProjectScanConfig(projectPath);
        ApiDocScanConfig projectConfig = hasProjectConfig
                ? store.getProjectScanConfig(projectPath)
                : globalConfig.copy();
        ConfigEditor projectEditor = new ConfigEditor(projectConfig);
        JCheckBox projectOverride = new JCheckBox("Use project-specific settings", hasProjectConfig);
        projectOverride.setEnabled(projectAvailable);
        projectEditor.setEnabled(projectAvailable && hasProjectConfig);
        projectOverride.addActionListener(event -> projectEditor.setEnabled(projectOverride.isSelected()));

        JPanel projectPanel = new JPanel(new BorderLayout(0, 8));
        projectPanel.add(projectOverride, BorderLayout.NORTH);
        projectPanel.add(projectEditor, BorderLayout.CENTER);
        if (!projectAvailable) {
            projectPanel.add(new JLabel("Enter a project path to configure an override."), BorderLayout.SOUTH);
        }

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Global defaults", globalEditor);
        tabs.addTab("Current project", projectPanel);
        tabs.setPreferredSize(new Dimension(620, 430));

        int result = JOptionPane.showConfirmDialog(parent, tabs, "API source scan settings",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return false;
        }

        store.saveGlobalScanConfig(globalEditor.getConfig());
        if (projectAvailable) {
            if (projectOverride.isSelected()) {
                store.saveProjectScanConfig(projectPath, projectEditor.getConfig());
            } else {
                store.removeProjectScanConfig(projectPath);
            }
        }
        return true;
    }

    private static final class ConfigEditor extends JPanel {

        private final JTextArea includePatterns = new JTextArea(6, 48);
        private final JTextArea excludePatterns = new JTextArea(7, 48);
        private final JSpinner threadCount;
        private final JSpinner parallelThreshold;

        private ConfigEditor(ApiDocScanConfig config) {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

            includePatterns.setText(String.join(System.lineSeparator(), config.getIncludePatterns()));
            excludePatterns.setText(String.join(System.lineSeparator(), config.getExcludePatterns()));
            threadCount = new JSpinner(new SpinnerNumberModel(config.getThreadCount(), 1, 64, 1));
            parallelThreshold = new JSpinner(new SpinnerNumberModel(config.getParallelThreshold(), 1, 100000, 1));

            add(new JLabel("Include patterns (one glob per line)"));
            add(new JScrollPane(includePatterns));
            add(Box.createVerticalStrut(8));
            add(new JLabel("Exclude patterns (one glob per line)"));
            add(new JScrollPane(excludePatterns));
            add(Box.createVerticalStrut(8));
            add(numberRow("Parser threads", threadCount));
            add(numberRow("Parallel parsing threshold", parallelThreshold));
        }

        private ApiDocScanConfig getConfig() {
            ApiDocScanConfig config = new ApiDocScanConfig();
            config.setIncludePatterns(lines(includePatterns.getText()));
            config.setExcludePatterns(lines(excludePatterns.getText()));
            config.setThreadCount((Integer) threadCount.getValue());
            config.setParallelThreshold((Integer) parallelThreshold.getValue());
            return config;
        }

        @Override
        public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            includePatterns.setEnabled(enabled);
            excludePatterns.setEnabled(enabled);
            threadCount.setEnabled(enabled);
            parallelThreshold.setEnabled(enabled);
        }

        private static JComponent numberRow(String label, JSpinner spinner) {
            JPanel row = new JPanel();
            row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.add(new JLabel(label + ": "));
            row.add(spinner);
            row.add(Box.createHorizontalGlue());
            return row;
        }

        private static List<String> lines(String value) {
            return Arrays.stream(value.split("\\R"))
                    .map(String::trim)
                    .filter(line -> !line.isEmpty())
                    .toList();
        }
    }
}
