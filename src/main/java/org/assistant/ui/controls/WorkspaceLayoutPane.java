package org.assistant.ui.controls;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * A reusable desktop workspace layout with a multi-level navigation menu.
 *
 * <p>Pages are registered through {@link #addPage(Page)}. The control owns the
 * menu tree, page switching, selection state, and common workspace styling so
 * callers only need to provide page metadata and a Swing view.</p>
 */
public class WorkspaceLayoutPane extends JPanel {

    private static final Color SIDEBAR_BACKGROUND = new Color(247, 249, 252);
    private static final Color HEADER_BACKGROUND = Color.WHITE;
    private static final Color CONTENT_BACKGROUND = new Color(250, 251, 253);
    private static final Color BORDER_COLOR = new Color(226, 231, 239);
    private static final Color TEXT_COLOR = new Color(36, 54, 75);
    private static final Color MUTED_TEXT_COLOR = new Color(105, 119, 139);
    private static final Color ACCENT_COLOR = new Color(47, 111, 237);
    private static final Color SELECTED_BACKGROUND = new Color(232, 241, 255);
    private static final Color HOVER_BACKGROUND = new Color(239, 246, 255);
    private static final Color TOP_MENU_BACKGROUND = SIDEBAR_BACKGROUND;
    private static final Color TOP_MENU_FOREGROUND = TEXT_COLOR;
    private static final Color TOP_MENU_SELECTION = ACCENT_COLOR;
    private static final int SIDEBAR_WIDTH = 248;
    private static final int COLLAPSED_SIDEBAR_WIDTH = 72;
    private static final int TOP_MENU_HEIGHT = 38;
    private static final List<String> DEFAULT_TOP_MENUS = List.of(
            "File", "Edit", "View", "Navigate", "Tools", "Help");

    private final JPanel menuContainer = new JPanel();
    private final JPanel contentPanel = new JPanel(new CardLayout());
    private final JLabel pageTitleLabel = new JLabel();
    private final JLabel breadcrumbLabel = new JLabel();
    private final JPanel statusBar = new JPanel(new BorderLayout());
    private final JLabel statusMessageLabel = new JLabel("Ready");
    private final JLabel pageStatusLabel = new JLabel();
    private final JPanel sidebar = new JPanel(new BorderLayout());
    private final JPanel mainArea = new JPanel(new BorderLayout());
    private final JLabel brandIconLabel = new JLabel(new WorkspaceMarkIcon());
    private final JPanel brandTextPanel = new JPanel();
    private final JSplitPane workspaceSplitPane = new JSplitPane();
    private final JButton sidebarToggleButton = new JButton();
    private final JMenuBar topMenuBar = new JMenuBar();
    private final Map<String, JMenu> topMenus = new LinkedHashMap<>();
    private final Map<String, Page> pages = new LinkedHashMap<>();
    private Consumer<Page> pageSelectionListener;
    private String selectedPageId;
    private boolean sidebarCollapsed;
    private int expandedSidebarWidth = SIDEBAR_WIDTH;

    public WorkspaceLayoutPane() {
        super(new BorderLayout());
        setBorder(BorderFactory.createLineBorder(BORDER_COLOR));
        setBackground(CONTENT_BACKGROUND);

        add(createTopMenuBar(), BorderLayout.NORTH);
        createSidebar();
        createMainArea();
        workspaceSplitPane.setOrientation(JSplitPane.HORIZONTAL_SPLIT);
        workspaceSplitPane.setLeftComponent(sidebar);
        workspaceSplitPane.setRightComponent(mainArea);
        workspaceSplitPane.setResizeWeight(0);
        workspaceSplitPane.setDividerLocation(SIDEBAR_WIDTH);
        workspaceSplitPane.setDividerSize(6);
        workspaceSplitPane.setContinuousLayout(true);
        workspaceSplitPane.setBorder(null);
        add(workspaceSplitPane, BorderLayout.CENTER);
        add(createStatusBar(), BorderLayout.SOUTH);
    }

    /**
     * Adds a top-level application menu, preserving the registration order.
     */
    public JMenu addTopMenu(String title) {
        Objects.requireNonNull(title, "title");
        if (title.isBlank()) {
            throw new IllegalArgumentException("Menu title must not be blank");
        }
        JMenu menu = topMenus.get(title);
        if (menu == null) {
            menu = new JMenu(title);
            styleTopMenu(menu);
            topMenus.put(title, menu);
            topMenuBar.add(menu);
            topMenuBar.revalidate();
            topMenuBar.repaint();
        }
        return menu;
    }

    /**
     * Adds an item to a top-level application menu.
     */
    public JMenuItem addTopMenuItem(String menuTitle, String itemTitle, ActionListener listener) {
        Objects.requireNonNull(listener, "listener");
        JMenuItem item = new JMenuItem(itemTitle);
        item.addActionListener(listener);
        styleTopMenuItem(item);
        addTopMenu(menuTitle).add(item);
        return item;
    }

    public void addTopMenuSeparator(String menuTitle) {
        addTopMenu(menuTitle).addSeparator();
    }

    public JMenuBar getTopMenuBar() {
        return topMenuBar;
    }

    /**
     * Registers or replaces a page and rebuilds the navigation tree.
     */
    public void addPage(Page page) {
        Objects.requireNonNull(page, "page");
        Page previous = pages.put(page.id(), page);
        if (previous != null) {
            contentPanel.remove(previous.view());
        }
        contentPanel.add(page.view(), page.id());
        rebuildMenu();

        if (selectedPageId == null || selectedPageId.equals(page.id())) {
            selectPage(page.id());
        }
    }

    public void removePage(String pageId) {
        Page removed = pages.remove(pageId);
        if (removed == null) {
            return;
        }
        contentPanel.remove(removed.view());
        rebuildMenu();
        if (pageId.equals(selectedPageId)) {
            selectedPageId = null;
            if (!pages.isEmpty()) {
                selectPage(pages.keySet().iterator().next());
            } else {
                pageTitleLabel.setText("");
                breadcrumbLabel.setText("");
            }
        }
    }

    public void selectPage(String pageId) {
        Page page = pages.get(pageId);
        if (page == null) {
            return;
        }
        selectedPageId = pageId;
        ((CardLayout) contentPanel.getLayout()).show(contentPanel, pageId);
        pageTitleLabel.setText(page.title());
        breadcrumbLabel.setText(page.breadcrumb());
        pageStatusLabel.setText("Active: " + page.title());
        rebuildMenu();
        if (pageSelectionListener != null) {
            pageSelectionListener.accept(page);
        }
    }

    public Page getSelectedPage() {
        return selectedPageId == null ? null : pages.get(selectedPageId);
    }

    public void setPageSelectionListener(Consumer<Page> listener) {
        this.pageSelectionListener = listener;
    }

    public JComponent getContentPanel() {
        return contentPanel;
    }

    public JComponent getMenuContainer() {
        return menuContainer;
    }

    public JSplitPane getWorkspaceSplitPane() {
        return workspaceSplitPane;
    }

    public boolean isSidebarCollapsed() {
        return sidebarCollapsed;
    }

    public void setSidebarCollapsed(boolean collapsed) {
        if (collapsed == sidebarCollapsed) {
            return;
        }
        if (collapsed) {
            expandedSidebarWidth = Math.max(COLLAPSED_SIDEBAR_WIDTH, workspaceSplitPane.getDividerLocation());
        }
        sidebarCollapsed = collapsed;
        workspaceSplitPane.setDividerLocation(
                collapsed ? COLLAPSED_SIDEBAR_WIDTH : expandedSidebarWidth);
        brandIconLabel.setVisible(!collapsed);
        brandTextPanel.setVisible(!collapsed);
        sidebarToggleButton.setIcon(new SidebarToggleIcon(collapsed));
        sidebarToggleButton.setToolTipText(collapsed ? "Expand navigation" : "Collapse navigation");
        menuContainer.setBorder(collapsed
                ? new EmptyBorder(4, 6, 14, 6)
                : new EmptyBorder(4, 10, 14, 10));
        updateNavigationPresentation();
        sidebar.revalidate();
        sidebar.repaint();
    }

    public JPanel getStatusBar() {
        return statusBar;
    }

    public void setStatusMessage(String message) {
        statusMessageLabel.setText(message == null ? "" : message);
    }

    public String getStatusMessage() {
        return statusMessageLabel.getText();
    }

    /**
     * Adds a custom component to the right side of the status bar.
     */
    public void addStatusComponent(JComponent component) {
        Objects.requireNonNull(component, "component");
        JPanel rightPanel = (JPanel) statusBar.getClientProperty("status.rightPanel");
        rightPanel.add(component);
        rightPanel.revalidate();
        rightPanel.repaint();
    }

    private JMenuBar createTopMenuBar() {
        topMenuBar.setOpaque(true);
        topMenuBar.setBackground(TOP_MENU_BACKGROUND);
        topMenuBar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_COLOR));
        topMenuBar.setPreferredSize(new Dimension(0, TOP_MENU_HEIGHT));
        topMenuBar.setBorderPainted(true);

        DEFAULT_TOP_MENUS.forEach(this::addTopMenu);
        installFileMenuItems();
        installEditMenuItems();
        installViewMenuItems();
        installNavigateMenuItems();
        installToolsMenuItems();
        addTopMenuItem("Help", "About Work Assistant", this::showAboutDialog);
        return topMenuBar;
    }

    private void installFileMenuItems() {
        addTopMenuItem("File", "Exit", this::closeWorkspace)
                .setAccelerator(KeyStroke.getKeyStroke("alt F4"));
    }

    private void installEditMenuItems() {
        JMenuItem cut = addTopMenuItem("Edit", "Cut",
                event -> new DefaultEditorKit.CutAction().actionPerformed(event));
        cut.setAccelerator(KeyStroke.getKeyStroke("control X"));

        JMenuItem copy = addTopMenuItem("Edit", "Copy",
                event -> new DefaultEditorKit.CopyAction().actionPerformed(event));
        copy.setAccelerator(KeyStroke.getKeyStroke("control C"));

        JMenuItem paste = addTopMenuItem("Edit", "Paste",
                event -> new DefaultEditorKit.PasteAction().actionPerformed(event));
        paste.setAccelerator(KeyStroke.getKeyStroke("control V"));

        addTopMenuSeparator("Edit");
        JMenuItem selectAll = addTopMenuItem("Edit", "Select All",
                event -> selectFocusedText());
        selectAll.setAccelerator(KeyStroke.getKeyStroke("control A"));
    }

    private void installViewMenuItems() {
        addTopMenuItem("View", "Refresh Navigation", event -> {
            rebuildMenu();
            setStatusMessage("Navigation refreshed");
        });
    }

    private void installNavigateMenuItems() {
        JMenuItem previous = addTopMenuItem("Navigate", "Previous Tool",
                event -> selectAdjacentPage(-1));
        previous.setAccelerator(KeyStroke.getKeyStroke("alt LEFT"));

        JMenuItem next = addTopMenuItem("Navigate", "Next Tool",
                event -> selectAdjacentPage(1));
        next.setAccelerator(KeyStroke.getKeyStroke("alt RIGHT"));
    }

    private void installToolsMenuItems() {
        addTopMenuItem("Tools", "Show Active Tool", event -> {
            Page selectedPage = getSelectedPage();
            setStatusMessage(selectedPage == null
                    ? "No tool selected"
                    : "Active tool: " + selectedPage.title());
        });
    }

    private void selectAdjacentPage(int offset) {
        if (pages.isEmpty()) {
            setStatusMessage("No tools available");
            return;
        }

        List<Page> orderedPages = new ArrayList<>(pages.values());
        orderedPages.sort(Comparator.comparingInt(Page::order).thenComparing(Page::title));
        int currentIndex = 0;
        for (int i = 0; i < orderedPages.size(); i++) {
            if (orderedPages.get(i).id().equals(selectedPageId)) {
                currentIndex = i;
                break;
            }
        }

        int nextIndex = Math.floorMod(currentIndex + offset, orderedPages.size());
        selectPage(orderedPages.get(nextIndex).id());
    }

    private void selectFocusedText() {
        Component focusOwner = KeyboardFocusManager
                .getCurrentKeyboardFocusManager()
                .getFocusOwner();
        if (focusOwner instanceof JTextComponent textComponent) {
            textComponent.selectAll();
        }
    }

    private JPanel createStatusBar() {
        statusBar.setOpaque(true);
        statusBar.setBackground(new Color(244, 246, 249));
        statusBar.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_COLOR));
        statusBar.setPreferredSize(new Dimension(0, 28));

        statusMessageLabel.setFont(statusMessageLabel.getFont().deriveFont(Font.PLAIN, 12f));
        statusMessageLabel.setForeground(MUTED_TEXT_COLOR);
        statusMessageLabel.setBorder(new EmptyBorder(0, 12, 0, 12));
        statusBar.add(statusMessageLabel, BorderLayout.WEST);

        pageStatusLabel.setFont(pageStatusLabel.getFont().deriveFont(Font.PLAIN, 12f));
        pageStatusLabel.setForeground(MUTED_TEXT_COLOR);
        pageStatusLabel.setBorder(new EmptyBorder(0, 12, 0, 12));

        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        rightPanel.setOpaque(false);
        rightPanel.add(pageStatusLabel);
        statusBar.putClientProperty("status.rightPanel", rightPanel);
        statusBar.add(rightPanel, BorderLayout.EAST);
        return statusBar;
    }

    private void styleTopMenu(JMenu menu) {
        menu.setOpaque(true);
        menu.setBackground(TOP_MENU_BACKGROUND);
        menu.setForeground(TOP_MENU_FOREGROUND);
        menu.setFont(menu.getFont().deriveFont(Font.PLAIN, 14f));
        menu.setBorder(new EmptyBorder(0, 10, 0, 10));
        menu.setMargin(new Insets(0, 0, 0, 0));
        menu.getPopupMenu().setBorder(BorderFactory.createLineBorder(BORDER_COLOR));
        menu.addMenuListener(new MenuListener() {
            @Override
            public void menuSelected(MenuEvent event) {
                menu.setBackground(TOP_MENU_SELECTION);
                menu.setForeground(Color.WHITE);
            }

            @Override
            public void menuDeselected(MenuEvent event) {
                resetTopMenuColors(menu);
            }

            @Override
            public void menuCanceled(MenuEvent event) {
                resetTopMenuColors(menu);
            }
        });
        menu.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent event) {
                if (!menu.isSelected()) {
                    menu.setBackground(TOP_MENU_SELECTION);
                    menu.setForeground(Color.WHITE);
                }
            }

            @Override
            public void mouseExited(MouseEvent event) {
                if (!menu.isSelected()) {
                    resetTopMenuColors(menu);
                }
            }
        });
    }

    private void resetTopMenuColors(JMenu menu) {
        menu.setBackground(TOP_MENU_BACKGROUND);
        menu.setForeground(TOP_MENU_FOREGROUND);
    }

    private void styleTopMenuItem(JMenuItem item) {
        item.setFont(item.getFont().deriveFont(Font.PLAIN, 13f));
        item.setForeground(TEXT_COLOR);
        item.setOpaque(true);
        item.setBackground(Color.WHITE);
        item.setBorder(new EmptyBorder(7, 12, 7, 28));
        item.putClientProperty("JMenuItem.selectionBackground", TOP_MENU_SELECTION);
        item.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent event) {
                item.setBackground(SELECTED_BACKGROUND);
                item.setForeground(ACCENT_COLOR);
            }

            @Override
            public void mouseExited(MouseEvent event) {
                item.setBackground(Color.WHITE);
                item.setForeground(TEXT_COLOR);
            }
        });
    }

    private void closeWorkspace(ActionEvent event) {
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window != null) {
            window.dispose();
        }
    }

    private void showAboutDialog(ActionEvent event) {
        Window window = SwingUtilities.getWindowAncestor(this);
        JOptionPane.showMessageDialog(
                window,
                "Work Assistant",
                "About",
                JOptionPane.INFORMATION_MESSAGE);
    }

    private void createSidebar() {
        sidebar.setPreferredSize(new Dimension(SIDEBAR_WIDTH, 0));
        sidebar.setMinimumSize(new Dimension(COLLAPSED_SIDEBAR_WIDTH, 0));
        sidebar.setBackground(SIDEBAR_BACKGROUND);
        sidebar.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, BORDER_COLOR));

        JPanel brandPanel = new JPanel(new BorderLayout(10, 0));
        brandPanel.setOpaque(false);
        brandPanel.setBorder(new EmptyBorder(18, 18, 18, 18));
        brandPanel.add(brandIconLabel, BorderLayout.WEST);

        brandTextPanel.setOpaque(false);
        brandTextPanel.setLayout(new BoxLayout(brandTextPanel, BoxLayout.Y_AXIS));
        JLabel brandLabel = new JLabel("Work Assistant");
        brandLabel.setFont(brandLabel.getFont().deriveFont(Font.BOLD, 15f));
        brandLabel.setForeground(TEXT_COLOR);
        JLabel brandHint = new JLabel("Desktop workspace");
        brandHint.setFont(brandHint.getFont().deriveFont(Font.PLAIN, 11f));
        brandHint.setForeground(MUTED_TEXT_COLOR);
        brandTextPanel.add(brandLabel);
        brandTextPanel.add(Box.createVerticalStrut(3));
        brandTextPanel.add(brandHint);
        brandPanel.add(brandTextPanel, BorderLayout.CENTER);

        sidebarToggleButton.setIcon(new SidebarToggleIcon(false));
        sidebarToggleButton.setToolTipText("Collapse navigation");
        sidebarToggleButton.setPreferredSize(new Dimension(28, 28));
        sidebarToggleButton.setBorder(new EmptyBorder(4, 4, 4, 4));
        sidebarToggleButton.setContentAreaFilled(false);
        sidebarToggleButton.setFocusPainted(false);
        sidebarToggleButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        sidebarToggleButton.addActionListener(event -> setSidebarCollapsed(!sidebarCollapsed));
        brandPanel.add(sidebarToggleButton, BorderLayout.EAST);
        sidebar.add(brandPanel, BorderLayout.NORTH);

        menuContainer.setOpaque(false);
        menuContainer.setBorder(new EmptyBorder(4, 10, 14, 10));
        menuContainer.setLayout(new BoxLayout(menuContainer, BoxLayout.Y_AXIS));
        JScrollPane menuScrollPane = new JScrollPane(menuContainer);
        menuScrollPane.setBorder(null);
        menuScrollPane.setOpaque(false);
        menuScrollPane.getViewport().setOpaque(false);
        menuScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        menuScrollPane.setWheelScrollingEnabled(true);
        JScrollBar verticalScrollBar = menuScrollPane.getVerticalScrollBar();
        verticalScrollBar.setUnitIncrement(32);
        verticalScrollBar.setBlockIncrement(192);
        sidebar.add(menuScrollPane, BorderLayout.CENTER);
    }

    private void createMainArea() {
        mainArea.setBackground(CONTENT_BACKGROUND);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(HEADER_BACKGROUND);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_COLOR));

        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        heading.setBorder(new EmptyBorder(16, 24, 15, 24));

        pageTitleLabel.setFont(pageTitleLabel.getFont().deriveFont(Font.BOLD, 20f));
        pageTitleLabel.setForeground(TEXT_COLOR);
        breadcrumbLabel.setFont(breadcrumbLabel.getFont().deriveFont(Font.PLAIN, 12f));
        breadcrumbLabel.setForeground(MUTED_TEXT_COLOR);
        heading.add(pageTitleLabel);
        heading.add(Box.createVerticalStrut(5));
        heading.add(breadcrumbLabel);
        header.add(heading, BorderLayout.WEST);
        mainArea.add(header, BorderLayout.NORTH);

        contentPanel.setBackground(CONTENT_BACKGROUND);
        contentPanel.setBorder(new EmptyBorder(20, 24, 24, 24));
        mainArea.add(contentPanel, BorderLayout.CENTER);
    }

    private void rebuildMenu() {
        menuContainer.removeAll();
        MenuNode root = createMenuTree();
        for (MenuNode child : root.children.values()) {
            renderNode(child, 0, menuContainer);
            menuContainer.add(Box.createVerticalStrut(4));
        }
        menuContainer.revalidate();
        menuContainer.repaint();
    }

    private MenuNode createMenuTree() {
        MenuNode root = new MenuNode("", "");
        List<Page> sortedPages = new ArrayList<>(pages.values());
        sortedPages.sort(Comparator.comparingInt(Page::order).thenComparing(Page::title));

        for (Page page : sortedPages) {
            MenuNode current = root;
            for (String segment : page.menuSegments()) {
                current = current.children.computeIfAbsent(segment,
                        key -> new MenuNode(key, key));
            }
            MenuNode leaf = current.children.computeIfAbsent(page.title(),
                    key -> new MenuNode(page.id(), page.title()));
            leaf.page = page;
            leaf.id = page.id();
            leaf.icon = page.icon();
        }
        return root;
    }

    private void renderNode(MenuNode node, int depth, JPanel parent) {
        if (node.page == null) {
            JPanel group = new JPanel();
            group.setOpaque(false);
            group.setLayout(new BoxLayout(group, BoxLayout.Y_AXIS));

            JButton groupButton = createMenuButton(node, depth, false);
            JPanel childPanel = new JPanel();
            childPanel.setOpaque(false);
            childPanel.setLayout(new BoxLayout(childPanel, BoxLayout.Y_AXIS));
            boolean expanded = depth == 0 || containsSelectedPage(node);
            childPanel.setVisible(expanded);
            groupButton.setIcon(new ChevronIcon(expanded));
            groupButton.addActionListener(event -> {
                boolean nextState = !childPanel.isVisible();
                childPanel.setVisible(nextState);
                groupButton.setIcon(new ChevronIcon(nextState));
                menuContainer.revalidate();
            });
            group.add(groupButton);

            for (MenuNode child : node.children.values()) {
                renderNode(child, depth + 1, childPanel);
            }
            group.add(childPanel);
            parent.add(group);
            return;
        }

        JButton pageButton = createMenuButton(node, depth, true);
        pageButton.addActionListener(event -> selectPage(node.page.id()));
        parent.add(pageButton);
    }

    private JButton createMenuButton(MenuNode node, int depth, boolean leaf) {
        String label = node.label;
        Icon icon = node.icon == null ? iconForLabel(label) : node.icon;
        JButton button = new JButton(label, icon);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setIconTextGap(10);
        button.setFont(button.getFont().deriveFont(leaf ? Font.PLAIN : Font.BOLD, 13f));
        button.setForeground(leaf ? TEXT_COLOR : MUTED_TEXT_COLOR);
        button.setBorder(new EmptyBorder(9, 10 + depth * 16, 9, 10));
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setOpaque(false);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        button.putClientProperty("workspace.menu.label", label);
        button.putClientProperty("workspace.menu.depth", depth);
        button.putClientProperty("workspace.menu.leaf", leaf);
        button.putClientProperty("workspace.menu.pageId", node.page == null ? null : node.page.id());

        boolean selected = node.page != null && node.page.id().equals(selectedPageId);
        if (leaf) {
            if (selected) {
                button.setOpaque(true);
                button.setBackground(SELECTED_BACKGROUND);
                button.setForeground(ACCENT_COLOR);
                button.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 3, 0, 0, ACCENT_COLOR),
                        new EmptyBorder(9, 7 + depth * 16, 9, 10)));
            }
            installNavigationHover(button, selected, TEXT_COLOR);
        } else {
            installNavigationHover(button, false, MUTED_TEXT_COLOR);
        }
        updateNavigationButtonPresentation(button);
        return button;
    }

    private void updateNavigationPresentation() {
        updateNavigationPresentation(menuContainer);
    }

    private void updateNavigationPresentation(Container container) {
        for (Component component : container.getComponents()) {
            if (component instanceof JButton button
                    && button.getClientProperty("workspace.menu.label") != null) {
                updateNavigationButtonPresentation(button);
            }
            if (component instanceof Container childContainer) {
                updateNavigationPresentation(childContainer);
            }
        }
    }

    private void updateNavigationButtonPresentation(JButton button) {
        String label = (String) button.getClientProperty("workspace.menu.label");
        Integer depth = (Integer) button.getClientProperty("workspace.menu.depth");
        Boolean leaf = (Boolean) button.getClientProperty("workspace.menu.leaf");
        String pageId = (String) button.getClientProperty("workspace.menu.pageId");
        boolean selected = pageId != null && pageId.equals(selectedPageId);
        int menuDepth = depth == null ? 0 : depth;

        button.setText(sidebarCollapsed ? "" : label);
        button.setHorizontalAlignment(sidebarCollapsed
                ? SwingConstants.CENTER
                : SwingConstants.LEFT);
        button.setIconTextGap(sidebarCollapsed ? 0 : 10);
        button.setToolTipText(sidebarCollapsed ? label : null);

        if (selected) {
            button.setOpaque(true);
            button.setBackground(SELECTED_BACKGROUND);
            button.setForeground(ACCENT_COLOR);
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 3, 0, 0, ACCENT_COLOR),
                    new EmptyBorder(9, sidebarCollapsed ? 0 : 7 + menuDepth * 16, 9, 10)));
        } else {
            button.setOpaque(false);
            button.setBackground(null);
            button.setForeground(Boolean.TRUE.equals(leaf) ? TEXT_COLOR : MUTED_TEXT_COLOR);
            button.setBorder(new EmptyBorder(
                    9, sidebarCollapsed ? 0 : 10 + menuDepth * 16, 9, 10));
        }
    }

    private void installNavigationHover(JButton button, boolean selected, Color defaultForeground) {
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent event) {
                if (!selected) {
                    button.setOpaque(true);
                    button.setBackground(HOVER_BACKGROUND);
                    button.setForeground(ACCENT_COLOR);
                }
            }

            @Override
            public void mouseExited(MouseEvent event) {
                if (!selected) {
                    button.setOpaque(false);
                    button.setBackground(null);
                    button.setForeground(defaultForeground);
                }
            }
        });
    }

    private boolean containsSelectedPage(MenuNode node) {
        if (node.page != null && node.page.id().equals(selectedPageId)) {
            return true;
        }
        for (MenuNode child : node.children.values()) {
            if (containsSelectedPage(child)) {
                return true;
            }
        }
        return false;
    }

    public static Icon iconForLabel(String label) {
        String value = label == null ? "" : label.toLowerCase();
        if (value.contains("sql") || value.contains("database") || value.contains("datasource")
                || value.contains("jdbc") || value.contains("schema")) {
            return new WorkspaceIcon(IconKind.DATABASE);
        }
        if (value.contains("json") || value.contains("html") || value.contains("xml")
                || value.contains("text") || value.contains("excel")) {
            return new WorkspaceIcon(IconKind.DATA);
        }
        if (value.contains("api") || value.contains("mybatis") || value.contains("java")
                || value.contains("maven") || value.contains("crud")) {
            return new WorkspaceIcon(IconKind.CODE);
        }
        if (value.contains("file") || value.contains("annotat")) {
            return new WorkspaceIcon(IconKind.FILE);
        }
        if (value.contains("prompt") || value.contains("template")) {
            return new WorkspaceIcon(IconKind.SPARK);
        }
        return new WorkspaceIcon(IconKind.WORKSPACE);
    }

    public record Page(String id, String title, String menuPath, Icon icon,
                       JComponent view, int order) {

        public Page {
            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException("Page id must not be blank");
            }
            if (title == null || title.isBlank()) {
                throw new IllegalArgumentException("Page title must not be blank");
            }
            Objects.requireNonNull(view, "view");
            menuPath = menuPath == null ? "" : menuPath.trim();
        }

        public Page(String id, String title, String menuPath, JComponent view) {
            this(id, title, menuPath, null, view, Integer.MIN_VALUE);
        }

        public Page(String id, String title, String menuPath, Icon icon, JComponent view) {
            this(id, title, menuPath, icon, view, Integer.MIN_VALUE);
        }

        public List<String> menuSegments() {
            if (menuPath.isBlank()) {
                return List.of();
            }
            List<String> segments = new ArrayList<>();
            for (String segment : menuPath.split("[/>]")) {
                String normalized = segment.trim();
                if (!normalized.isEmpty()) {
                    segments.add(normalized);
                }
            }
            return segments;
        }

        public String breadcrumb() {
            List<String> segments = new ArrayList<>(menuSegments());
            segments.add(title);
            return String.join("  /  ", segments);
        }
    }

    private static final class MenuNode {
        private String id;
        private final String label;
        private Icon icon;
        private Page page;
        private final Map<String, MenuNode> children = new LinkedHashMap<>();

        private MenuNode(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    private enum IconKind {
        WORKSPACE, DATABASE, DATA, CODE, FILE, SPARK
    }

    private static final class WorkspaceMarkIcon implements Icon {
        @Override
        public int getIconWidth() {
            return 28;
        }

        @Override
        public int getIconHeight() {
            return 28;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D graphics = (Graphics2D) g.create();
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(ACCENT_COLOR);
            graphics.fillRoundRect(x, y, 28, 28, 8, 8);
            graphics.setColor(Color.WHITE);
            graphics.fillRoundRect(x + 7, y + 7, 14, 14, 3, 3);
            graphics.setColor(ACCENT_COLOR);
            graphics.fillRect(x + 10, y + 10, 3, 8);
            graphics.fillRect(x + 15, y + 10, 3, 8);
            graphics.dispose();
        }
    }

    private static final class SidebarToggleIcon implements Icon {
        private final boolean collapsed;

        private SidebarToggleIcon(boolean collapsed) {
            this.collapsed = collapsed;
        }

        @Override
        public int getIconWidth() {
            return 18;
        }

        @Override
        public int getIconHeight() {
            return 18;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D graphics = (Graphics2D) g.create();
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(MUTED_TEXT_COLOR);
            graphics.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (collapsed) {
                // Collapsed state: separator on the left and a right-pointing arrow.
                graphics.drawLine(x + 4, y + 3, x + 4, y + 15);
                graphics.drawLine(x + 7, y + 4, x + 12, y + 9);
                graphics.drawLine(x + 12, y + 9, x + 7, y + 14);
            } else {
                // Expanded state: a left-pointing arrow toward the sidebar and a separator.
                graphics.drawLine(x + 14, y + 3, x + 14, y + 15);
                graphics.drawLine(x + 11, y + 4, x + 6, y + 9);
                graphics.drawLine(x + 6, y + 9, x + 11, y + 14);
            }
            graphics.dispose();
        }
    }

    private static final class ChevronIcon implements Icon {
        private final boolean expanded;

        private ChevronIcon(boolean expanded) {
            this.expanded = expanded;
        }

        @Override
        public int getIconWidth() {
            return 10;
        }

        @Override
        public int getIconHeight() {
            return 10;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D graphics = (Graphics2D) g.create();
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(MUTED_TEXT_COLOR);
            graphics.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (expanded) {
                graphics.drawLine(x + 2, y + 3, x + 5, y + 6);
                graphics.drawLine(x + 5, y + 6, x + 8, y + 3);
            } else {
                graphics.drawLine(x + 3, y + 2, x + 6, y + 5);
                graphics.drawLine(x + 6, y + 5, x + 3, y + 8);
            }
            graphics.dispose();
        }
    }

    private static final class WorkspaceIcon implements Icon {
        private final IconKind kind;

        private WorkspaceIcon(IconKind kind) {
            this.kind = kind;
        }

        @Override
        public int getIconWidth() {
            return 18;
        }

        @Override
        public int getIconHeight() {
            return 18;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D graphics = (Graphics2D) g.create();
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(MUTED_TEXT_COLOR);
            graphics.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            switch (kind) {
                case DATABASE -> {
                    graphics.drawOval(x + 3, y + 2, 12, 5);
                    graphics.drawLine(x + 3, y + 4, x + 3, y + 14);
                    graphics.drawLine(x + 15, y + 4, x + 15, y + 14);
                    graphics.drawArc(x + 3, y + 11, 12, 5, 180, 180);
                }
                case DATA -> {
                    graphics.drawRect(x + 3, y + 2, 12, 14);
                    graphics.drawLine(x + 3, y + 6, x + 15, y + 6);
                    graphics.drawLine(x + 7, y + 2, x + 7, y + 16);
                    graphics.drawLine(x + 11, y + 6, x + 11, y + 16);
                }
                case CODE -> {
                    graphics.drawLine(x + 7, y + 3, x + 3, y + 9);
                    graphics.drawLine(x + 3, y + 9, x + 7, y + 15);
                    graphics.drawLine(x + 11, y + 3, x + 15, y + 9);
                    graphics.drawLine(x + 15, y + 9, x + 11, y + 15);
                }
                case FILE -> {
                    graphics.drawRect(x + 4, y + 2, 10, 14);
                    graphics.drawLine(x + 10, y + 2, x + 14, y + 6);
                    graphics.drawLine(x + 10, y + 2, x + 10, y + 6);
                    graphics.drawLine(x + 10, y + 6, x + 14, y + 6);
                }
                case SPARK -> {
                    graphics.drawLine(x + 9, y + 2, x + 9, y + 7);
                    graphics.drawLine(x + 9, y + 11, x + 9, y + 16);
                    graphics.drawLine(x + 2, y + 9, x + 7, y + 9);
                    graphics.drawLine(x + 11, y + 9, x + 16, y + 9);
                    graphics.drawLine(x + 4, y + 4, x + 7, y + 7);
                    graphics.drawLine(x + 11, y + 11, x + 14, y + 14);
                    graphics.drawLine(x + 14, y + 4, x + 11, y + 7);
                    graphics.drawLine(x + 7, y + 11, x + 4, y + 14);
                }
                case WORKSPACE -> {
                    graphics.drawRoundRect(x + 3, y + 3, 12, 12, 3, 3);
                    graphics.drawLine(x + 6, y + 7, x + 12, y + 7);
                    graphics.drawLine(x + 6, y + 11, x + 12, y + 11);
                }
            }
            graphics.dispose();
        }
    }
}
