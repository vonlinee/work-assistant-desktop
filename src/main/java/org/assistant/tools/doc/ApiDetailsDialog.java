package org.assistant.tools.doc;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Displays parsed request, response, and mock data for one API endpoint.
 */
public class ApiDetailsDialog extends JDialog {

    private static final Map<String, Color> METHOD_COLORS = Map.of(
            "GET", new Color(0x09, 0x69, 0xDA),
            "POST", new Color(0x1A, 0x7F, 0x37),
            "PUT", new Color(0x9A, 0x67, 0x00),
            "DELETE", new Color(0xCF, 0x22, 0x2E),
            "PATCH", new Color(0x08, 0x7F, 0x5B),
            "HEAD", new Color(0x82, 0x50, 0xDF),
            "OPTIONS", new Color(0x05, 0x50, 0xAE));

    public ApiDetailsDialog(Window owner, WebApiInfo api) {
        super(owner, "API Details: " + api.getMethod() + " " + api.getPath(), ModalityType.MODELESS);
        setSize(1080, 760);
        setMinimumSize(new java.awt.Dimension(860, 560));
        setLocationRelativeTo(owner);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout());
        root.add(createHeaderPanel(api), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Overview", createOverviewPanel(api));
        tabs.addTab("Request", createRequestPanel(api));
        tabs.addTab("Response", createResponsePanel(api));
        tabs.addTab("Mock Data", new MockDataPanel(api));
        root.add(tabs, BorderLayout.CENTER);

        setContentPane(root);
    }

    private Component createHeaderPanel(WebApiInfo api) {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        Color separatorColor = UIManager.getColor("Separator.foreground");
        if (separatorColor == null) {
            separatorColor = Color.LIGHT_GRAY;
        }
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, separatorColor),
                BorderFactory.createEmptyBorder(14, 14, 12, 14)));

        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        titleRow.setOpaque(false);
        titleRow.add(methodBadge(api.getMethod()));

        JLabel path = new JLabel(empty(api.getPath()));
        path.setFont(path.getFont().deriveFont(Font.BOLD, 20f));
        titleRow.add(path);
        panel.add(titleRow, BorderLayout.NORTH);

        JTextArea summary = new JTextArea(empty(api.getSummary()));
        summary.setEditable(false);
        summary.setOpaque(false);
        summary.setLineWrap(true);
        summary.setWrapStyleWord(true);
        summary.setFont(summary.getFont().deriveFont(Font.PLAIN, 13f));
        summary.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 2));
        panel.add(summary, BorderLayout.CENTER);

        return panel;
    }

    private Component createOverviewPanel(WebApiInfo api) {
        JPanel panel = new JPanel(new GridBagLayout());
        // panel.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        int row = 0;
        addValue(panel, row++, "Method", api.getMethod());
        addValue(panel, row++, "Path", api.getPath());
        addValue(panel, row++, "Summary", api.getSummary());
        addValue(panel, row++, "Controller", api.getControllerClass());
        addValue(panel, row++, "Java Method", api.getMethodName());
        addValue(panel, row++, "Tags", api.getTags().isEmpty() ? "" : String.join(", ", api.getTags()));
        addValue(panel, row++, "Consumes", join(api.getConsumes()));
        addValue(panel, row++, "Produces", join(api.getProduces()));
        addValue(panel, row++, "Return Type", api.getReturnType());
        addValue(panel, row++, "Deprecated", api.isDeprecated() ? "Yes" : "No");

        JLabel descriptionLabel = new JLabel("Description");
        descriptionLabel.setFont(descriptionLabel.getFont().deriveFont(Font.BOLD));
        GridBagConstraints labelConstraints = constraints(0, row, 1, 0);
        labelConstraints.anchor = GridBagConstraints.NORTHWEST;
        panel.add(descriptionLabel, labelConstraints);
        JTextArea description = new JTextArea(empty(api.getDescription()), 8, 72);
        description.setEditable(false);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setBackground(panel.getBackground());
        description.setBorder(BorderFactory.createEmptyBorder());
        GridBagConstraints descriptionConstraints = constraints(1, row, 1, 1);
        descriptionConstraints.fill = GridBagConstraints.BOTH;
        panel.add(new JScrollPane(description), descriptionConstraints);

        // Give the unused vertical space to a trailing row so the overview content stays top-aligned.
        GridBagConstraints fillerConstraints = new GridBagConstraints();
        fillerConstraints.gridx = 0;
        fillerConstraints.gridy = row + 1;
        fillerConstraints.gridwidth = 2;
        fillerConstraints.weightx = 1;
        fillerConstraints.weighty = 1;
        fillerConstraints.fill = GridBagConstraints.VERTICAL;
        panel.add(new JPanel(), fillerConstraints);
        return panel;
    }

    private Component createRequestPanel(WebApiInfo api) {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        panel.add(new JLabel("Consumes: " + join(api.getConsumes())), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("All (" + api.getParams().size() + ")", parameterTable(api.getParams()));
        tabs.addTab("Query (" + api.getParamsByLocation(ParamLocation.QUERY).size() + ")",
                parameterTable(api.getParamsByLocation(ParamLocation.QUERY)));
        tabs.addTab("Path (" + api.getParamsByLocation(ParamLocation.PATH).size() + ")",
                parameterTable(api.getParamsByLocation(ParamLocation.PATH)));
        tabs.addTab("Header (" + api.getParamsByLocation(ParamLocation.HEADER).size() + ")",
                parameterTable(api.getParamsByLocation(ParamLocation.HEADER)));
        tabs.addTab("Cookie (" + api.getParamsByLocation(ParamLocation.COOKIE).size() + ")",
                parameterTable(api.getParamsByLocation(ParamLocation.COOKIE)));
        tabs.addTab("Form (" + api.getParamsByLocation(ParamLocation.FORM).size() + ")",
                parameterTable(api.getParamsByLocation(ParamLocation.FORM)));
        tabs.addTab("Payload Fields", fieldTable(requestFieldRows(api)));
        panel.add(tabs, BorderLayout.CENTER);
        return panel;
    }

    private Component createResponsePanel(WebApiInfo api) {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        panel.add(new JLabel("Produces: " + join(api.getProduces()) + "    Return Type: " + empty(api.getReturnType())),
                BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Responses", responseTable(api));
        tabs.addTab("Headers", responseHeaderTable(api));
        tabs.addTab("Fields", fieldTable(responseFieldRows(api)));
        panel.add(tabs, BorderLayout.CENTER);
        return panel;
    }

    private Component parameterTable(List<ApiParam> params) {
        List<Object[]> rows = new ArrayList<>();
        for (ApiParam param : params) {
            rows.add(new Object[] {
                    param.getName(), param.getIn(), param.getDataType(), param.isRequired(), param.getDefaultValue(),
                    param.getDescription(), param.getExample()
            });
        }
        return table(rows, new String[] { "Name", "Location", "Type", "Required", "Default", "Description", "Example" },
                new int[] { 150, 90, 160, 80, 150, 320, 180 });
    }

    private Component responseTable(WebApiInfo api) {
        List<Object[]> rows = new ArrayList<>();
        if (api.getResponses().isEmpty()) {
            rows.add(new Object[] { "200", "Successful operation", api.getReturnType(), join(api.getProduces()) });
        } else {
            for (ApiResponseInfo response : api.getResponses()) {
                rows.add(new Object[] {
                        response.getStatusCode(), response.getDescription(), response.getDataType(),
                        join(response.getMediaTypes())
                });
            }
        }
        return table(rows, new String[] { "Status", "Description", "Type", "Media Type" },
                new int[] { 90, 320, 180, 180 });
    }

    private Component responseHeaderTable(WebApiInfo api) {
        List<Object[]> rows = new ArrayList<>();
        for (ApiResponseInfo response : api.getResponses()) {
            for (ApiHeader header : response.getHeaders()) {
                rows.add(new Object[] {
                        response.getStatusCode(), header.getName(), header.getDataType(), header.isRequired(),
                        header.getDescription(), header.getExample()
                });
            }
        }
        return table(rows, new String[] { "Status", "Name", "Type", "Required", "Description", "Example" },
                new int[] { 90, 160, 120, 80, 260, 180 });
    }

    private List<Object[]> requestFieldRows(WebApiInfo api) {
        List<Object[]> rows = new ArrayList<>();
        for (ApiParam param : api.getParams()) {
            if (param.getIn() == ParamLocation.BODY || param.getIn() == ParamLocation.FORM) {
                addFieldRows(rows, param.getName(), param.getFields());
            }
        }
        return rows;
    }

    private List<Object[]> responseFieldRows(WebApiInfo api) {
        List<Object[]> rows = new ArrayList<>();
        if (api.getResponses().isEmpty()) {
            addFieldRows(rows, "200", api.getReturnTypeFields());
        } else {
            for (ApiResponseInfo response : api.getResponses()) {
                List<FieldInfo> fields = response.getFields().isEmpty()
                        ? api.getReturnTypeFields() : response.getFields();
                addFieldRows(rows, response.getStatusCode(), fields);
            }
        }
        return rows;
    }

    private Component fieldTable(List<Object[]> rows) {
        return table(rows, new String[] { "Owner", "Field", "Type", "Required", "Description", "Example", "Default" },
                new int[] { 100, 220, 150, 80, 260, 160, 160 });
    }

    private void addFieldRows(List<Object[]> rows, String owner, List<FieldInfo> fields) {
        addFieldRows(rows, owner, "", fields);
    }

    private void addFieldRows(List<Object[]> rows, String owner, String prefix, List<FieldInfo> fields) {
        if (fields == null) {
            return;
        }
        for (FieldInfo field : fields) {
            String fieldPath = prefix.isEmpty() ? field.getName() : prefix + "." + field.getName();
            rows.add(new Object[] {
                    owner, fieldPath, field.getType(), field.isRequired(), field.getDescription(), field.getExample(),
                    field.getDefaultValue()
            });
            addFieldRows(rows, owner, fieldPath, field.getChildren());
        }
    }

    private Component table(List<Object[]> rows, String[] columns, int[] widths) {
        DefaultTableModel model = new DefaultTableModel(rows.toArray(Object[][]::new), columns) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(model);
        table.setAutoCreateRowSorter(true);
        table.setRowHeight(26);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setReorderingAllowed(false);
        for (int index = 0; index < table.getColumnCount() && index < widths.length; index++) {
            table.getColumnModel().getColumn(index).setPreferredWidth(widths[index]);
        }
        return new JScrollPane(table);
    }

    private Component methodBadge(String method) {
        String key = method == null ? "" : method.toUpperCase(Locale.ROOT);
        Color color = METHOD_COLORS.getOrDefault(key, new Color(0x5A, 0x67, 0x76));
        JLabel badge = new JLabel(key.isBlank() ? "UNKNOWN" : key);
        badge.setOpaque(true);
        badge.setForeground(Color.WHITE);
        badge.setFont(badge.getFont().deriveFont(Font.BOLD, 12f));
        badge.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        badge.setBackground(color);
        return badge;
    }

    private void addValue(JPanel panel, int row, String label, String value) {
        JLabel name = new JLabel(label);
        name.setFont(name.getFont().deriveFont(Font.BOLD));
        panel.add(name, constraints(0, row, 1, 0));
        panel.add(new JLabel(empty(value)), constraints(1, row, 1, 1));
    }

    private GridBagConstraints constraints(int x, int y, int width, double weightX) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = x;
        constraints.gridy = y;
        constraints.gridwidth = width;
        constraints.weightx = weightX;
        constraints.insets = new Insets(4, 4, 4, 12);
        constraints.anchor = GridBagConstraints.WEST;
        constraints.fill = weightX > 0 ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
        return constraints;
    }

    private String join(List<String> values) {
        return values == null || values.isEmpty() ? "-" : String.join(", ", values);
    }

    private String empty(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}
