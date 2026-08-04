package org.assistant.tools.doc;

import org.assistant.tools.doc.export.ApiExporter;
import org.assistant.tools.doc.export.ApiExporterRegistry;
import org.assistant.tools.doc.parser.ApiDocScanPlan;
import org.assistant.tools.doc.parser.ProjectInfo;
import org.assistant.tools.doc.parser.WebApiScanner;
import org.assistant.ui.controls.Button;
import org.assistant.ui.controls.ComboBox;
import org.assistant.ui.controls.Label;
import org.assistant.ui.pane.BorderPane;
import org.assistant.ui.pane.HBox;
import org.assistant.ui.pane.ScrollPane;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.*;
import org.assistant.ui.controls.table.TreeTable;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;

/**
 * Swing UI pane for the API Doc tool.
 * <p>
 * Provides project path input, parse button, API tree preview with
 * checkboxes, format selector, and export buttons.
 * </p>
 */
public class ApiDocToolPane extends BorderPane {

    private static final Logger log = LoggerFactory.getLogger(ApiDocToolPane.class);

    /** HTTP method -> (light theme, dark theme) text color pair. */
    private static final Map<String, Color[]> METHOD_TEXT_COLORS = Map.of(
            "GET", new Color[] { new Color(0x09, 0x69, 0xDA), new Color(0x58, 0xA6, 0xFF) },
            "POST", new Color[] { new Color(0x1A, 0x7F, 0x37), new Color(0x3F, 0xB9, 0x50) },
            "PUT", new Color[] { new Color(0x9A, 0x67, 0x00), new Color(0xD2, 0x99, 0x22) },
            "DELETE", new Color[] { new Color(0xCF, 0x22, 0x2E), new Color(0xF8, 0x51, 0x49) },
            "PATCH", new Color[] { new Color(0x08, 0x7F, 0x5B), new Color(0x39, 0xD0, 0xB0) },
            "HEAD", new Color[] { new Color(0x82, 0x50, 0xDF), new Color(0xBC, 0x8C, 0xFF) },
            "OPTIONS", new Color[] { new Color(0x05, 0x50, 0xAE), new Color(0x79, 0xC0, 0xFF) });

    private final ComboBox<String> projectPathCombo;
    private final TreeTable<Object> apiTable;
    private ApiTreeTableModel treeModel;
    private DefaultMutableTreeNode rootNode;
    private final ComboBox<String> formatCombo;
    private final JTextField groupFilterField;
    private final JTextField sourceFileFilterField;
    private final JTextField pathFilterField;
    private final JComboBox<String> methodFilterCombo;
    private final JTextField summaryFilterField;
    private final JComboBox<String> selectedFilterCombo;
    private final JLabel projectNameValue = new JLabel("-");
    private final JLabel projectVersionValue = new JLabel("-");
    private final JLabel buildToolValue = new JLabel("-");
    private final JLabel contextPathValue = new JLabel("/");
    private final JLabel accessUrlValue = new JLabel("-");
    private final JLabel apiCountValue = new JLabel("0");
    private final JLabel configurationValue = new JLabel("-");
    private final ApiDocWorkspaceStore workspaceStore;
    private ApiProject currentProject;

    public ApiDocToolPane() {
        workspaceStore = ApiDocWorkspaceStore.getInstance();

        // --- Top: project path + Browse + Parse ---
        HBox topBar = new HBox();
        topBar.add(new Label("Project Path:"));

        projectPathCombo = new ComboBox<>();
        projectPathCombo.setEditable(true);
        projectPathCombo.setPreferredSize(640, 25);
        projectPathCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 25));
        loadProjectHistory(workspaceStore.getLastProjectPath());
        topBar.add(projectPathCombo);

        Button browseBtn = new Button("Browse");
        browseBtn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                JFileChooser chooser = new JFileChooser();
                chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
                chooser.setDialogTitle("Select Java Project Root");
                Path initialDir = workspaceStore.getDefaultProjectDirectory();
                if (Files.isDirectory(initialDir)) {
                    chooser.setCurrentDirectory(initialDir.toFile());
                }
                int result = chooser.showOpenDialog(ApiDocToolPane.this);
                if (result == JFileChooser.APPROVE_OPTION) {
                    String selectedPath = chooser.getSelectedFile().getAbsolutePath();
                    setProjectPathInput(selectedPath);
                    rememberProjectPath(selectedPath);
                }
            }
        });
        topBar.add(browseBtn);

        Button settingsBtn = new Button("Scan Settings");
        settingsBtn.addActionListener(event -> ApiDocScanSettingsDialog.show(
                ApiDocToolPane.this, workspaceStore, getProjectPathInput()));
        topBar.add(settingsBtn);

        Button parseBtn = new Button("Parse");
        parseBtn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                doParse();
            }
        });
        topBar.add(parseBtn);

        setTop(topBar);

        // --- Center: API tree table ---
        apiTable = new TreeTable<>();
        rootNode = new DefaultMutableTreeNode("APIs");
        treeModel = new ApiTreeTableModel(rootNode);
        treeModel.bindTable(apiTable);
        apiTable.setRowHeight(28);

        installMethodCellRenderer();

        groupFilterField = new JTextField();
        sourceFileFilterField = new JTextField();
        pathFilterField = new JTextField();
        methodFilterCombo = new JComboBox<>(new String[] {
                "All", "GET", "POST", "PUT", "DELETE", "PATCH", "HEAD", "OPTIONS" });
        summaryFilterField = new JTextField();
        selectedFilterCombo = new JComboBox<>(new String[] { "All", "Selected", "Unselected" });
        installFilterListeners();

        apiTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) {
                    int row = apiTable.rowAtPoint(e.getPoint());
                    if (row >= 0) {
                        int modelRow = apiTable.convertRowIndexToModel(row);
                        TreeNode node = treeModel.getVisibleNodes().get(modelRow);
                        if (node.getAllowsChildren()) {
                            treeModel.toggleNode(node);
                        } else if (node instanceof DefaultMutableTreeNode && ((DefaultMutableTreeNode) node)
                                .getUserObject() instanceof ApiTreeTableModel.ApiInfoWrapper) {
                            ApiTreeTableModel.ApiInfoWrapper aw = (ApiTreeTableModel.ApiInfoWrapper) ((DefaultMutableTreeNode) node)
                                    .getUserObject();
                            showApiDetails(aw.api);
                        }
                    }
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (e.isPopupTrigger())
                    showPopup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (e.isPopupTrigger())
                    showPopup(e);
            }

            private void showPopup(MouseEvent e) {
                int row = apiTable.rowAtPoint(e.getPoint());
                if (row >= 0) {
                    apiTable.setRowSelectionInterval(row, row);
                    int modelRow = apiTable.convertRowIndexToModel(row);
                    TreeNode node = treeModel.getVisibleNodes().get(modelRow);
                    if (node instanceof DefaultMutableTreeNode && ((DefaultMutableTreeNode) node)
                            .getUserObject() instanceof ApiTreeTableModel.ApiInfoWrapper) {
                        ApiTreeTableModel.ApiInfoWrapper aw = (ApiTreeTableModel.ApiInfoWrapper) ((DefaultMutableTreeNode) node)
                                .getUserObject();
                        JPopupMenu menu = new JPopupMenu();
                        JMenuItem detailsItem = new JMenuItem("View API Details");
                        detailsItem.addActionListener(event -> showApiDetails(aw.api));
                        menu.add(detailsItem);
                        menu.show(e.getComponent(), e.getX(), e.getY());
                    }
                }
            }
        });

        ScrollPane scrollPane = new ScrollPane();
        scrollPane.setViewportView(apiTable);
        JPanel tablePanel = new JPanel(new BorderLayout(0, 6));
        JPanel tableHeader = new JPanel();
        tableHeader.setLayout(new BoxLayout(tableHeader, BoxLayout.Y_AXIS));
        tableHeader.add(createProjectOverviewPanel());
        tableHeader.add(Box.createVerticalStrut(6));
        tableHeader.add(createFilterPanel());
        tablePanel.add(tableHeader, BorderLayout.NORTH);
        tablePanel.add(scrollPane, BorderLayout.CENTER);
        setCenter(tablePanel);

        // --- Bottom: format selector + export ---
        HBox bottomBar = new HBox();
        bottomBar.add(new Label("Export Format:"));

        ApiExporterRegistry registry = ApiExporterRegistry.getInstance();
        formatCombo = new ComboBox<>();
        for (String name : registry.getFormatNames()) {
            formatCombo.addItem(name);
        }
        bottomBar.add(formatCombo);

        Button exportBtn = new Button("Export All");
        exportBtn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                doExport(currentProject);
            }
        });
        bottomBar.add(exportBtn);

        Button exportSelectedBtn = new Button("Export Selected");
        exportSelectedBtn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                ApiProject selected = buildSelectedProject();
                if (selected != null) {
                    doExport(selected);
                }
            }
        });
        bottomBar.add(exportSelectedBtn);

        Button selectAllBtn = new Button("Select All");
        selectAllBtn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                setAllChecked(true);
            }
        });
        bottomBar.add(selectAllBtn);

        Button deselectAllBtn = new Button("Deselect All");
        deselectAllBtn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                setAllChecked(false);
            }
        });
        bottomBar.add(deselectAllBtn);

        setBottom(bottomBar);
    }

    private void doParse() {
        String projectPath = getProjectPathInput();
        if (projectPath.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter a project path.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Path path = Path.of(projectPath);
        if (!path.toFile().isDirectory()) {
            JOptionPane.showMessageDialog(this, "Invalid directory: " + projectPath, "Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        WebApiScanner scanner = new WebApiScanner();
        ApiDocScanConfig config = workspaceStore.getEffectiveScanConfig(projectPath);
        ProgressDialog searchProgress = createProgressDialog("Searching API source files", true, 0);
        SwingWorker<ApiDocScanPlan, Void> searchWorker = new SwingWorker<>() {
            @Override
            protected ApiDocScanPlan doInBackground() {
                return scanner.createScanPlan(path, config);
            }

            @Override
            protected void done() {
                searchProgress.dialog().dispose();
                try {
                    ApiDocScanPlan plan = get();
                    showScanSummaryAndParse(scanner, plan, projectPath);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    showParseError("File search failed", e.getCause());
                }
            }
        };
        searchWorker.execute();
        searchProgress.dialog().setVisible(true);
    }

    private void showScanSummaryAndParse(WebApiScanner scanner, ApiDocScanPlan plan, String projectPath) {
        String message = "Java files found: " + plan.getTotalJavaFiles()
                + "\nFiles to parse: " + plan.getEffectiveFileCount()
                + "\nFiltered files: " + plan.getFilteredFileCount()
                + "\nParser workers: " + plan.getWorkerCount();
        int choice = JOptionPane.showConfirmDialog(this, message, "API source scan summary",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.INFORMATION_MESSAGE);
        if (choice == JOptionPane.OK_OPTION) {
            parseScanPlan(scanner, plan, projectPath);
        }
    }

    private void parseScanPlan(WebApiScanner scanner, ApiDocScanPlan plan, String projectPath) {
        ProgressDialog progress = createProgressDialog("Parsing API definitions", false,
                Math.max(1, plan.getEffectiveFileCount()));

        class ParseWorker extends SwingWorker<ApiProject, ParseProgress> {
            @Override
            protected ApiProject doInBackground() {
                return scanner.scan(plan, (completed, total, file) ->
                        publish(new ParseProgress(completed, total, file.getFileName().toString())));
            }

            @Override
            protected void process(List<ParseProgress> updates) {
                ParseProgress update = updates.get(updates.size() - 1);
                progress.progressBar().setValue(update.completed());
                progress.progressBar().setString(update.completed() + " / " + update.total());
                progress.fileLabel().setText(update.fileName());
            }

            @Override
            protected void done() {
                progress.dialog().dispose();
                try {
                    currentProject = get();
                    rememberProjectPath(projectPath);
                    int apiCount = populateApiTable(currentProject);
                    updateProjectOverview(plan.getProjectInfo(), currentProject, apiCount);
                    JOptionPane.showMessageDialog(ApiDocToolPane.this,
                            "Parsed " + apiCount + " API endpoints from "
                                    + currentProject.getGroups().size() + " controllers.",
                            "Parse Complete", JOptionPane.INFORMATION_MESSAGE);
                } catch (CancellationException ignored) {
                    // Cancellation is an expected user action.
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    showParseError("Parse failed", e.getCause());
                }
            }
        }

        ParseWorker worker = new ParseWorker();
        progress.cancelButton().addActionListener(event -> worker.cancel(true));
        worker.execute();
        progress.dialog().setVisible(true);
    }

    private int populateApiTable(ApiProject project) {
        rootNode = new DefaultMutableTreeNode("APIs");
        int apiCount = 0;
        for (ApiGroup group : project.getGroups()) {
            DefaultMutableTreeNode groupNode = new DefaultMutableTreeNode(
                    new ApiTreeTableModel.ApiGroupWrapper(group));
            for (WebApiInfo api : group.getApis()) {
                groupNode.add(new DefaultMutableTreeNode(new ApiTreeTableModel.ApiInfoWrapper(api, group)));
                apiCount++;
            }
            rootNode.add(groupNode);
        }

        treeModel.unbindTable();
        treeModel = new ApiTreeTableModel(rootNode);
        treeModel.bindTable(apiTable);
        installMethodCellRenderer();
        applyTableFilters();
        return apiCount;
    }

    private JPanel createFilterPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        String[] labels = { "Group", "Method", "API Path", "Source File", "Summary", "Selected" };
        JComponent[] fields = {
                groupFilterField, methodFilterCombo, pathFilterField, sourceFileFilterField, summaryFilterField,
                selectedFilterCombo
        };
        double[] weights = { 0.16, 0.08, 0.22, 0.24, 0.22, 0.08 };
        for (int index = 0; index < fields.length; index++) {
            GridBagConstraints labelConstraints = new GridBagConstraints();
            labelConstraints.gridx = index;
            labelConstraints.gridy = 0;
            labelConstraints.anchor = GridBagConstraints.WEST;
            labelConstraints.insets = new Insets(0, index == 0 ? 0 : 4, 2, 4);
            panel.add(new JLabel(labels[index]), labelConstraints);

            GridBagConstraints fieldConstraints = new GridBagConstraints();
            fieldConstraints.gridx = index;
            fieldConstraints.gridy = 1;
            fieldConstraints.weightx = weights[index];
            fieldConstraints.fill = GridBagConstraints.HORIZONTAL;
            fieldConstraints.insets = new Insets(0, index == 0 ? 0 : 4, 0, 4);
            panel.add(fields[index], fieldConstraints);
        }
        return panel;
    }

    private void installMethodCellRenderer() {
        for (int index = 0; index < apiTable.getColumnModel().getColumnCount(); index++) {
            javax.swing.table.TableColumn column = apiTable.getColumnModel().getColumn(index);
            if (column.getModelIndex() == 2) {
                column.setCellRenderer(new MethodCellRenderer());
                return;
            }
        }
    }

    private JPanel createProjectOverviewPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        Color separatorColor = UIManager.getColor("Separator.foreground");
        if (separatorColor == null) {
            separatorColor = Color.LIGHT_GRAY;
        }
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, separatorColor),
                BorderFactory.createEmptyBorder(8, 4, 8, 4)));
        addOverviewItem(panel, 0, 0, "Project", projectNameValue, 0.20);
        addOverviewItem(panel, 1, 0, "Version", projectVersionValue, 0.12);
        addOverviewItem(panel, 2, 0, "Build", buildToolValue, 0.12);
        addOverviewItem(panel, 3, 0, "Context Path", contextPathValue, 0.18);
        addOverviewItem(panel, 4, 0, "APIs", apiCountValue, 0.08);
        addOverviewItem(panel, 0, 1, "Access URL", accessUrlValue, 0.45);
        addOverviewItem(panel, 2, 1, "Configuration", configurationValue, 0.55);
        return panel;
    }

    private void addOverviewItem(JPanel panel, int gridX, int gridY, String label, JLabel value, double weight) {
        JPanel item = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        JLabel name = new JLabel(label + ":");
        name.setForeground(UIManager.getColor("Label.disabledForeground"));
        value.setFont(value.getFont().deriveFont(Font.BOLD));
        item.add(name);
        item.add(value);

        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = gridX;
        constraints.gridy = gridY;
        constraints.gridwidth = gridY == 1 ? 2 : 1;
        constraints.weightx = weight;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.anchor = GridBagConstraints.WEST;
        panel.add(item, constraints);
    }

    private void updateProjectOverview(ProjectInfo info, ApiProject project, int apiCount) {
        projectNameValue.setText(displayValue(project.getProjectName()));
        projectVersionValue.setText(displayValue(project.getVersion()));
        buildToolValue.setText(info.getBuildTool().name());
        contextPathValue.setText(info.getContextPath() == null || info.getContextPath().isBlank()
                ? "/" : info.getContextPath());
        accessUrlValue.setText(info.getAccessUrl());
        apiCountValue.setText(String.valueOf(apiCount));
        if (info.getConfigurationFile() == null) {
            configurationValue.setText("-");
            configurationValue.setToolTipText(null);
        } else {
            configurationValue.setText(info.getConfigurationFile().getFileName().toString());
            configurationValue.setToolTipText(info.getConfigurationFile().toAbsolutePath().normalize().toString());
        }
    }

    private String displayValue(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    private void installFilterListeners() {
        DocumentListener documentListener = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                applyTableFilters();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                applyTableFilters();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                applyTableFilters();
            }
        };
        groupFilterField.getDocument().addDocumentListener(documentListener);
        sourceFileFilterField.getDocument().addDocumentListener(documentListener);
        pathFilterField.getDocument().addDocumentListener(documentListener);
        summaryFilterField.getDocument().addDocumentListener(documentListener);
        methodFilterCombo.addActionListener(event -> applyTableFilters());
        selectedFilterCombo.addActionListener(event -> applyTableFilters());
    }

    private void applyTableFilters() {
        if (treeModel == null) {
            return;
        }
        String method = "All".equals(methodFilterCombo.getSelectedItem())
                ? "" : String.valueOf(methodFilterCombo.getSelectedItem());
        Boolean selected = switch (String.valueOf(selectedFilterCombo.getSelectedItem())) {
            case "Selected" -> Boolean.TRUE;
            case "Unselected" -> Boolean.FALSE;
            default -> null;
        };
        treeModel.applyFilters(groupFilterField.getText(), sourceFileFilterField.getText(),
                pathFilterField.getText(), method, summaryFilterField.getText(), selected);
    }

    private ProgressDialog createProgressDialog(String title, boolean indeterminate, int maximum) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        JProgressBar progressBar = new JProgressBar(0, maximum);
        progressBar.setIndeterminate(indeterminate);
        progressBar.setStringPainted(!indeterminate);
        JLabel fileLabel = new JLabel(indeterminate ? "Searching..." : "Waiting to start...");
        JButton cancelButton = new JButton("Cancel");
        cancelButton.setVisible(!indeterminate);

        JPanel content = new JPanel();
        content.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        progressBar.setAlignmentX(Component.LEFT_ALIGNMENT);
        fileLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        cancelButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(progressBar);
        content.add(Box.createVerticalStrut(8));
        content.add(fileLabel);
        content.add(Box.createVerticalStrut(8));
        content.add(cancelButton);
        dialog.setContentPane(content);
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        dialog.setSize(460, indeterminate ? 125 : 165);
        dialog.setLocationRelativeTo(this);
        return new ProgressDialog(dialog, progressBar, fileLabel, cancelButton);
    }

    private void showParseError(String title, Throwable error) {
        log.error(title, error);
        String message = error == null ? "Unknown error" : error.getMessage();
        JOptionPane.showMessageDialog(this, title + ": " + message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    private record ParseProgress(int completed, int total, String fileName) {
    }

    private record ProgressDialog(JDialog dialog, JProgressBar progressBar, JLabel fileLabel, JButton cancelButton) {
    }

    private void doExport(ApiProject projectToExport) {
        if (projectToExport == null || projectToExport.getGroups().isEmpty()) {
            JOptionPane.showMessageDialog(this, "No API data to export. Parse a project first.",
                    "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String formatName = (String) formatCombo.getSelectedItem();
        if (formatName == null)
            return;

        ApiExporterRegistry registry = ApiExporterRegistry.getInstance();
        Optional<ApiExporter> exporterOpt = registry.getExporter(formatName);
        if (exporterOpt.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Unknown format: " + formatName,
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        ApiExporter exporter = exporterOpt.get();

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export API Documentation");
        Path initialExportDir = workspaceStore.getDefaultExportDirectory();
        if (Files.isDirectory(initialExportDir)) {
            chooser.setCurrentDirectory(initialExportDir.toFile());
        }
        String defaultName = (currentProject.getProjectName() != null ? currentProject.getProjectName() : "api")
                + "-api." + exporter.getFileExtension();
        chooser.setSelectedFile(new File(defaultName));
        int result = chooser.showSaveDialog(this);
        if (result != JFileChooser.APPROVE_OPTION)
            return;

        File outputFile = chooser.getSelectedFile();

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            exporter.export(projectToExport, outputFile);
            File parent = outputFile.getAbsoluteFile().getParentFile();
            if (parent != null) {
                workspaceStore.rememberExportDirectory(parent.getAbsolutePath());
            }
            showExportSuccessDialog(outputFile);
        } catch (Exception ex) {
            log.error("Export failed", ex);
            JOptionPane.showMessageDialog(this,
                    "Export failed: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    private void showExportSuccessDialog(File outputFile) {
        String[] options = { "Open File", "Show in Explorer", "Close" };
        int choice = JOptionPane.showOptionDialog(this,
                "Exported to: " + outputFile.getAbsolutePath(),
                "Export Complete",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.INFORMATION_MESSAGE,
                null, options, options[0]);

        try {
            if (choice == 0 && Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(outputFile);
            } else if (choice == 1 && Desktop.isDesktopSupported()) {
                Runtime.getRuntime().exec(new String[] { "explorer.exe", "/select,", outputFile.getAbsolutePath() });
            }
        } catch (Exception ex) {
            log.error("Failed to open/show file", ex);
        }
    }

    /**
     * Build a filtered ApiProject from tree nodes with checked checkboxes.
     */
    private ApiProject buildSelectedProject() {
        if (currentProject == null) {
            JOptionPane.showMessageDialog(this, "No API data. Parse a project first.",
                    "Warning", JOptionPane.WARNING_MESSAGE);
            return null;
        }

        ApiProject filtered = new ApiProject();
        filtered.setProjectName(currentProject.getProjectName());
        filtered.setVersion(currentProject.getVersion());
        filtered.setDescription(currentProject.getDescription());
        filtered.setBasePath(currentProject.getBasePath());

        for (int i = 0; i < rootNode.getChildCount(); i++) {
            DefaultMutableTreeNode groupNode = (DefaultMutableTreeNode) rootNode.getChildAt(i);
            ApiTreeTableModel.ApiGroupWrapper gw = (ApiTreeTableModel.ApiGroupWrapper) groupNode.getUserObject();
            ApiGroup originalGroup = gw.group;

            List<WebApiInfo> checkedApis = new ArrayList<>();
            for (int j = 0; j < groupNode.getChildCount(); j++) {
                DefaultMutableTreeNode apiNode = (DefaultMutableTreeNode) groupNode.getChildAt(j);
                ApiTreeTableModel.ApiInfoWrapper aw = (ApiTreeTableModel.ApiInfoWrapper) apiNode.getUserObject();
                if (aw.isChecked) {
                    checkedApis.add(aw.api);
                }
            }

            if (!checkedApis.isEmpty()) {
                ApiGroup filteredGroup = new ApiGroup();
                filteredGroup.setName(originalGroup.getName());
                filteredGroup.setDisplayName(originalGroup.getDisplayName());
                filteredGroup.setDescription(originalGroup.getDescription());
                filteredGroup.setBasePath(originalGroup.getBasePath());
                filteredGroup.setControllerClass(originalGroup.getControllerClass());
                filteredGroup.setApis(checkedApis);
                filtered.addGroup(filteredGroup);
            }
        }

        if (filtered.getGroups().isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Please check one or more APIs to export.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        return filtered;
    }

    private void showApiDetails(WebApiInfo api) {
        ApiDetailsDialog dialog = new ApiDetailsDialog(
                SwingUtilities.getWindowAncestor(ApiDocToolPane.this), api);
        dialog.setVisible(true);
    }

    private void loadProjectHistory(String preferredPath) {
        projectPathCombo.removeAllItems();
        for (String item : workspaceStore.getRecentProjects()) {
            projectPathCombo.addItem(item);
        }

        String initialPath = preferredPath;
        if (initialPath == null || initialPath.isBlank()) {
            initialPath = workspaceStore.getLastProjectPath();
        }
        if (initialPath != null && !initialPath.isBlank()) {
            setProjectPathInput(initialPath);
        }
    }

    private void rememberProjectPath(String projectPath) {
        workspaceStore.rememberProjectPath(projectPath);
        loadProjectHistory(workspaceStore.getLastProjectPath());
    }

    private String getProjectPathInput() {
        if (projectPathCombo.isEditable()) {
            Object editorItem = projectPathCombo.getEditor().getItem();
            return editorItem == null ? "" : editorItem.toString().trim();
        }
        Object selectedItem = projectPathCombo.getSelectedItem();
        return selectedItem == null ? "" : selectedItem.toString().trim();
    }

    private void setProjectPathInput(String projectPath) {
        String value = projectPath == null ? "" : projectPath;
        projectPathCombo.setSelectedItem(value);
        if (projectPathCombo.isEditable()) {
            projectPathCombo.getEditor().setItem(value);
        }
    }

    private void setAllChecked(boolean checked) {
        for (int i = 0; i < rootNode.getChildCount(); i++) {
            DefaultMutableTreeNode groupNode = (DefaultMutableTreeNode) rootNode.getChildAt(i);
            ApiTreeTableModel.ApiGroupWrapper gw = (ApiTreeTableModel.ApiGroupWrapper) groupNode.getUserObject();
            gw.isChecked = checked;
            for (int j = 0; j < groupNode.getChildCount(); j++) {
                DefaultMutableTreeNode apiNode = (DefaultMutableTreeNode) groupNode.getChildAt(j);
                ApiTreeTableModel.ApiInfoWrapper aw = (ApiTreeTableModel.ApiInfoWrapper) apiNode.getUserObject();
                aw.isChecked = checked;
            }
        }
        applyTableFilters();
        treeModel.fireTableDataChanged();
    }

    static class MethodCellRenderer extends javax.swing.table.DefaultTableCellRenderer {
        MethodCellRenderer() {
            setHorizontalAlignment(SwingConstants.CENTER);
            setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            String method = value instanceof String ? ((String) value).toUpperCase(Locale.ROOT) : "";
            setText(method);
            setFont(table.getFont().deriveFont(Font.BOLD));

            Color background = isSelected ? table.getSelectionBackground() : table.getBackground();
            setBackground(background);
            setForeground(resolveMethodColor(method, background));
            return this;
        }

        static Color resolveMethodColor(String method, Color background) {
            boolean darkBackground = relativeLuminance(background) < 0.5;
            Color[] colors = METHOD_TEXT_COLORS.get(method);
            Color preferred = colors == null
                    ? (darkBackground ? new Color(0xC9, 0xD1, 0xD9) : new Color(0x57, 0x60, 0x6A))
                    : colors[darkBackground ? 1 : 0];
            return ensureContrast(preferred, background, 4.5);
        }

        private static Color ensureContrast(Color foreground, Color background, double minimumRatio) {
            if (contrastRatio(foreground, background) >= minimumRatio) {
                return foreground;
            }
            Color black = Color.BLACK;
            Color white = Color.WHITE;
            Color target = contrastRatio(black, background) >= contrastRatio(white, background) ? black : white;
            for (int step = 1; step <= 10; step++) {
                double amount = step / 10.0;
                Color candidate = blend(foreground, target, amount);
                if (contrastRatio(candidate, background) >= minimumRatio) {
                    return candidate;
                }
            }
            return target;
        }

        private static Color blend(Color from, Color to, double amount) {
            int red = (int) Math.round(from.getRed() + (to.getRed() - from.getRed()) * amount);
            int green = (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * amount);
            int blue = (int) Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * amount);
            return new Color(red, green, blue);
        }

        private static double contrastRatio(Color first, Color second) {
            double brighter = Math.max(relativeLuminance(first), relativeLuminance(second));
            double darker = Math.min(relativeLuminance(first), relativeLuminance(second));
            return (brighter + 0.05) / (darker + 0.05);
        }

        private static double relativeLuminance(Color color) {
            return 0.2126 * linearChannel(color.getRed())
                    + 0.7152 * linearChannel(color.getGreen())
                    + 0.0722 * linearChannel(color.getBlue());
        }

        private static double linearChannel(int channel) {
            double value = channel / 255.0;
            return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
        }
    }
}
