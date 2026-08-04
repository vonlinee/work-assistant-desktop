package org.assistant.tools.doc;

import org.assistant.ui.controls.table.TreeTable;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.tree.DefaultMutableTreeNode;
import java.awt.Color;

import static org.junit.jupiter.api.Assertions.*;

class ApiTreeTablePresentationTest {

    @Test
    void placesMethodBeforeApiPath() {
        TreeTable<Object> table = new TreeTable<>();
        ApiTreeTableModel model = new ApiTreeTableModel(new DefaultMutableTreeNode("APIs"));
        model.bindTable(table);

        assertEquals("Group", table.getColumnModel().getColumn(0).getHeaderValue());
        assertEquals("Method", table.getColumnModel().getColumn(1).getHeaderValue());
        assertEquals(2, table.getColumnModel().getColumn(1).getModelIndex());
        assertEquals("API Path", table.getColumnModel().getColumn(2).getHeaderValue());
        assertEquals(1, table.getColumnModel().getColumn(2).getModelIndex());
        assertEquals("Source File", table.getColumnModel().getColumn(3).getHeaderValue());
        assertEquals(5, table.getColumnModel().getColumn(3).getModelIndex());

        model.unbindTable();
    }

    @Test
    void rendersMethodAsThemeAwareTextWithoutBadgeBackground() {
        JTable table = new JTable(1, 1);
        table.setBackground(Color.WHITE);
        table.setSelectionBackground(new Color(0x2F, 0x7D, 0xBE));
        ApiDocToolPane.MethodCellRenderer renderer = new ApiDocToolPane.MethodCellRenderer();

        JLabel normal = (JLabel) renderer.getTableCellRendererComponent(table, "GET", false, false, 0, 0);
        assertEquals(table.getBackground(), normal.getBackground());
        assertTrue(contrastRatio(normal.getForeground(), normal.getBackground()) >= 4.5);

        JLabel selected = (JLabel) renderer.getTableCellRendererComponent(table, "DELETE", true, false, 0, 0);
        assertEquals(table.getSelectionBackground(), selected.getBackground());
        assertTrue(contrastRatio(selected.getForeground(), selected.getBackground()) >= 4.5);

        Color lightThemeColor = ApiDocToolPane.MethodCellRenderer.resolveMethodColor("POST", Color.WHITE);
        Color darkThemeColor = ApiDocToolPane.MethodCellRenderer.resolveMethodColor("POST", new Color(0x20, 0x20, 0x20));
        assertNotEquals(lightThemeColor, darkThemeColor);
        assertTrue(contrastRatio(darkThemeColor, new Color(0x20, 0x20, 0x20)) >= 4.5);
    }

    private double contrastRatio(Color first, Color second) {
        double brighter = Math.max(relativeLuminance(first), relativeLuminance(second));
        double darker = Math.min(relativeLuminance(first), relativeLuminance(second));
        return (brighter + 0.05) / (darker + 0.05);
    }

    private double relativeLuminance(Color color) {
        return 0.2126 * linearChannel(color.getRed())
                + 0.7152 * linearChannel(color.getGreen())
                + 0.0722 * linearChannel(color.getBlue());
    }

    private double linearChannel(int channel) {
        double value = channel / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
