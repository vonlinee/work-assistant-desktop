package org.assistant.tools.doc;

import org.assistant.ui.controls.Button;
import org.assistant.ui.controls.Label;
import org.assistant.ui.pane.BorderPane;
import org.assistant.ui.pane.HBox;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Font;

/**
 * Embeddable request and response mock-data view for one API endpoint.
 */
public class MockDataPanel extends JPanel {

    public MockDataPanel(WebApiInfo api) {
        super(new BorderLayout());
        String method = api.getMethod().toUpperCase();
        String mockUrl = MockDataGenerator.generateMockUrl(api);
        String mockHeaders = MockDataGenerator.generateMockHeaders(api.getParams());

        JPanel requestPanel;
        if ("GET".equals(method) || "DELETE".equals(method)) {
            requestPanel = createRequestTablePanel("Request Data", mockUrl, mockHeaders, api.getParams());
        } else {
            String mockBody = MockDataGenerator.generateMockRequest(api.getParams());
            requestPanel = createRequestBodyPanel("Request Data", mockUrl, mockHeaders, mockBody);
        }

        String mockResponse = MockDataGenerator.generateMockResponse(api.getReturnTypeFields(), api.getReturnType());
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                requestPanel, createMockPanel("Mock Response JSON", mockResponse));
        splitPane.setResizeWeight(0.5);
        add(splitPane, BorderLayout.CENTER);
    }

    private JPanel createRequestTablePanel(String title, String url, String headers, java.util.List<ApiParam> params) {
        BorderPane pane = new BorderPane();
        pane.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        pane.setTop(createRequestHeading(title, url, headers, null));

        java.util.List<ApiParam> list = params == null ? java.util.List.of() : params.stream()
                .filter(param -> param.getIn() != ParamLocation.BODY).toList();
        if (!list.isEmpty()) {
            Object[][] data = new Object[list.size()][3];
            for (int index = 0; index < list.size(); index++) {
                ApiParam param = list.get(index);
                data[index][0] = param.getName();
                data[index][1] = param.getIn() != null ? param.getIn().name() : "";
                data[index][2] = MockDataGenerator.getDummyValue(
                        param.getDataType(), param.getExample(), param.getDefaultValue());
            }
            pane.setCenter(new JScrollPane(new JTable(data, new String[] { "Name", "Location", "Mock Value" })));
        }
        return pane;
    }

    private JPanel createRequestBodyPanel(String title, String url, String headers, String body) {
        BorderPane pane = new BorderPane();
        pane.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        pane.setTop(createRequestHeading(title, url, headers, "Body JSON:"));
        JTextArea textArea = createTextArea(body);
        pane.setCenter(new JScrollPane(textArea));
        pane.setBottom(copyButtonBar("Copy JSON", textArea));
        return pane;
    }

    private JPanel createMockPanel(String title, String content) {
        BorderPane pane = new BorderPane();
        pane.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        Label titleLabel = new Label(title);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 14f));
        titleLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        pane.setTop(titleLabel);
        JTextArea textArea = createTextArea(content);
        pane.setCenter(new JScrollPane(textArea));
        pane.setBottom(copyButtonBar("Copy to Clipboard", textArea));
        return pane;
    }

    private Box createRequestHeading(String title, String url, String headers, String trailingLabel) {
        Box box = Box.createVerticalBox();
        Label titleLabel = new Label(title);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 14f));
        box.add(titleLabel);
        box.add(Box.createVerticalStrut(10));
        JTextArea urlArea = new JTextArea("URL: " + url);
        urlArea.setEditable(false);
        urlArea.setOpaque(false);
        urlArea.setLineWrap(true);
        box.add(urlArea);
        if (headers != null && !headers.isEmpty()) {
            box.add(Box.createVerticalStrut(5));
            JTextArea headerArea = new JTextArea("Headers:\n" + headers);
            headerArea.setEditable(false);
            headerArea.setOpaque(false);
            box.add(headerArea);
        }
        box.add(Box.createVerticalStrut(10));
        if (trailingLabel != null) {
            box.add(new JLabel(trailingLabel));
        }
        return box;
    }

    private JTextArea createTextArea(String content) {
        JTextArea textArea = new JTextArea(content);
        textArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        textArea.setTabSize(4);
        textArea.setEditable(true);
        textArea.setCaretPosition(0);
        return textArea;
    }

    private HBox copyButtonBar(String label, JTextArea textArea) {
        Button copyButton = new Button(label);
        copyButton.addActionListener(event -> {
            textArea.selectAll();
            textArea.copy();
            textArea.setCaretPosition(0);
        });
        HBox bar = new HBox();
        bar.add(copyButton);
        return bar;
    }
}
