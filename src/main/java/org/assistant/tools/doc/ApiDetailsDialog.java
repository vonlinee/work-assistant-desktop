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
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/**
 * Displays parsed request, response, and mock data for one API endpoint.
 */
public class ApiDetailsDialog extends JDialog {

    public ApiDetailsDialog(Window owner, WebApiInfo api) {
        super(owner, "API Details: " + api.getMethod() + " " + api.getPath(), ModalityType.MODELESS);
        setSize(980, 700);
        setMinimumSize(new java.awt.Dimension(760, 520));
        setLocationRelativeTo(owner);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Overview", createOverviewPanel(api));
        tabs.addTab("Request", createRequestPanel(api));
        tabs.addTab("Response", createResponsePanel(api));
        tabs.addTab("Mock Data", new MockDataPanel(api));
        setContentPane(tabs);
    }

    private Component createOverviewPanel(WebApiInfo api) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        int row = 0;
        addValue(panel, row++, "Method", api.getMethod());
        addValue(panel, row++, "Path", api.getPath());
        addValue(panel, row++, "Summary", api.getSummary());
        addValue(panel, row++, "Controller", api.getControllerClass());
        addValue(panel, row++, "Java Method", api.getMethodName());
        addValue(panel, row++, "Consumes", join(api.getConsumes()));
        addValue(panel, row++, "Produces", join(api.getProduces()));
        addValue(panel, row++, "Return Type", api.getReturnType());
        addValue(panel, row++, "Deprecated", api.isDeprecated() ? "Yes" : "No");

        JLabel descriptionLabel = new JLabel("Description");
        descriptionLabel.setFont(descriptionLabel.getFont().deriveFont(Font.BOLD));
        GridBagConstraints labelConstraints = constraints(0, row, 1, 0);
        labelConstraints.anchor = GridBagConstraints.NORTHWEST;
        panel.add(descriptionLabel, labelConstraints);
        JTextArea description = new JTextArea(empty(api.getDescription()), 6, 70);
        description.setEditable(false);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setBackground(panel.getBackground());
        GridBagConstraints descriptionConstraints = constraints(1, row, 1, 1);
        descriptionConstraints.fill = GridBagConstraints.BOTH;
        panel.add(new JScrollPane(description), descriptionConstraints);
        return panel;
    }

    private Component createRequestPanel(WebApiInfo api) {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        panel.add(new JLabel("Consumes: " + join(api.getConsumes())), BorderLayout.NORTH);

        List<ApiParam> requestParams = api.getParams().stream()
                .filter(param -> param.getIn() != ParamLocation.HEADER).toList();
        List<ApiParam> requestHeaders = api.getParamsByLocation(ParamLocation.HEADER);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Parameters (" + requestParams.size() + ")", parameterTable(requestParams));
        tabs.addTab("Headers (" + requestHeaders.size() + ")", parameterTable(requestHeaders));
        tabs.addTab("Body Fields", fieldTable(requestFieldRows(api)));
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
        return table(rows, new String[] { "Name", "Location", "Type", "Required", "Default", "Description", "Example" });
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
        return table(rows, new String[] { "Status", "Description", "Type", "Media Type" });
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
        return table(rows, new String[] { "Status", "Name", "Type", "Required", "Description", "Example" });
    }

    private List<Object[]> requestFieldRows(WebApiInfo api) {
        List<Object[]> rows = new ArrayList<>();
        for (ApiParam param : api.getParamsByLocation(ParamLocation.BODY)) {
            addFieldRows(rows, param.getName(), param.getFields());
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
        return table(rows, new String[] { "Owner", "Field", "Type", "Required", "Description", "Example", "Default" });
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

    private Component table(List<Object[]> rows, String[] columns) {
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
        for (int index = 0; index < table.getColumnCount(); index++) {
            table.getColumnModel().getColumn(index).setPreferredWidth(index == 5 ? 260 : 130);
        }
        return new JScrollPane(table);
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
