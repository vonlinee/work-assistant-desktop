package org.assistant.tools.doc;

import javax.swing.JDialog;
import java.awt.Window;

/**
 * Backward-compatible standalone wrapper around {@link MockDataPanel}.
 */
public class MockDataDialog extends JDialog {

    public MockDataDialog(Window owner, WebApiInfo api) {
        super(owner, "Mock Data: " + api.getMethod() + " " + api.getPath(), ModalityType.MODELESS);
        setSize(900, 600);
        setLocationRelativeTo(owner);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setContentPane(new MockDataPanel(api));
    }
}
