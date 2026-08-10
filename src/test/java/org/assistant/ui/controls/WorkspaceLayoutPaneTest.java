package org.assistant.ui.controls;

import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class WorkspaceLayoutPaneTest {

    @Test
    void createsIdeaStyleTopMenuBarWithExtensionPoints() {
        WorkspaceLayoutPane workspace = new WorkspaceLayoutPane();

        assertEquals(6, workspace.getTopMenuBar().getMenuCount());
        assertEquals("File", workspace.getTopMenuBar().getMenu(0).getText());
        assertEquals("Help", workspace.getTopMenuBar().getMenu(5).getText());
        assertEquals(1, workspace.getTopMenuBar().getMenu(0).getItemCount());
        assertEquals("Exit", workspace.getTopMenuBar().getMenu(0).getItem(0).getText());

        workspace.addTopMenuItem("Code", "Custom Action", event -> {
        });
        assertEquals(7, workspace.getTopMenuBar().getMenuCount());
        assertEquals("Code", workspace.getTopMenuBar().getMenu(6).getText());
        assertEquals("Custom Action", workspace.getTopMenuBar().getMenu(6).getItem(0).getText());
    }

    @Test
    void exposesStatusBarForWorkspaceStateAndExtensions() {
        WorkspaceLayoutPane workspace = new WorkspaceLayoutPane();

        workspace.setStatusMessage("Indexing project");
        JLabel customStatus = new JLabel("UTF-8");
        workspace.addStatusComponent(customStatus);

        assertEquals("Indexing project", workspace.getStatusMessage());
        assertSame(workspace.getStatusBar(), workspace.getStatusBar());
        assertEquals(2, workspace.getStatusBar().getComponentCount());
    }

    @Test
    void sidebarCanBeCollapsedAndExpandedThroughTheLayoutControl() {
        WorkspaceLayoutPane workspace = new WorkspaceLayoutPane();

        workspace.setSidebarCollapsed(true);
        assertEquals(72, workspace.getWorkspaceSplitPane().getDividerLocation());
        assertEquals(true, workspace.isSidebarCollapsed());

        workspace.setSidebarCollapsed(false);
        assertEquals(248, workspace.getWorkspaceSplitPane().getDividerLocation());
        assertEquals(false, workspace.isSidebarCollapsed());
    }

    @Test
    void pageMetadataSupportsNestedMenuPaths() {
        WorkspaceLayoutPane.Page page = new WorkspaceLayoutPane.Page(
                "java-bean",
                "Java Bean Generator",
                "Development > Code Generation / Java",
                new JPanel());

        assertEquals(
                List.of("Development", "Code Generation", "Java"),
                page.menuSegments());
        assertEquals(
                "Development  /  Code Generation  /  Java  /  Java Bean Generator",
                page.breadcrumb());
    }

    @Test
    void pagesCanBeRegisteredAndSwitchedThroughTheControlInterface() {
        WorkspaceLayoutPane workspace = new WorkspaceLayoutPane();
        JPanel firstView = new JPanel();
        JPanel secondView = new JPanel();
        WorkspaceLayoutPane.Page firstPage = new WorkspaceLayoutPane.Page(
                "first", "First", "Tools", firstView);
        WorkspaceLayoutPane.Page secondPage = new WorkspaceLayoutPane.Page(
                "second", "Second", "Tools / More", secondView);

        workspace.addPage(firstPage);
        workspace.addPage(secondPage);
        workspace.selectPage("second");

        assertSame(secondPage, workspace.getSelectedPage());
        assertEquals("Tools  /  More  /  Second", secondPage.breadcrumb());
        assertEquals(2, workspace.getContentPanel().getComponentCount());
    }
}
