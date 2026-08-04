package org.assistant.tools.doc;

import org.assistant.ui.controls.table.TreeTableModel;

import javax.swing.table.DefaultTableColumnModel;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeNode;
import java.util.Locale;

public class ApiTreeTableModel extends TreeTableModel {

    public ApiTreeTableModel(TreeNode rootNode) {
        super(rootNode, false);
    }

    @Override
    public Object getColumnValue(TreeNode node, int column) {
        if (node instanceof DefaultMutableTreeNode) {
            Object data = ((DefaultMutableTreeNode) node).getUserObject();
            if (data instanceof ApiGroupWrapper) {
                ApiGroupWrapper gw = (ApiGroupWrapper) data;
                switch (column) {
                    case 0:
                        return gw.group.getDisplayName();
                    case 1:
                        return gw.group.getBasePath();
                    case 2:
                        return "";
                    case 3:
                        return gw.group.getDescription();
                    case 4:
                        return gw.isChecked;
                    case 5:
                        return gw.group.getSourceFile();
                }
            } else if (data instanceof ApiInfoWrapper) {
                ApiInfoWrapper aw = (ApiInfoWrapper) data;
                switch (column) {
                    case 0:
                        return aw.group == null ? "" : aw.group.getDisplayName();
                    case 1:
                        return aw.api.getPath();
                    case 2:
                        return aw.api.getMethod().toUpperCase();
                    case 3:
                        return aw.api.getSummary() != null
                                ? aw.api.getSummary() + (aw.api.isDeprecated() ? " (DEPRECATED)" : "")
                                : (aw.api.isDeprecated() ? "DEPRECATED" : "");
                    case 4:
                        return aw.isChecked;
                    case 5:
                        return "";
                }
            }
        }
        return null;
    }

    @Override
    public Class<?> getColumnClass(int column) {
        if (column == 4) {
            return Boolean.class; // Renders as Checkbox
        }
        return Object.class;
    }

    @Override
    public boolean isCellEditable(int rowIndex, int columnIndex) {
        return columnIndex == 4; // Only the selected checkbox column is editable
    }

    @Override
    public void setColumnValue(TreeNode node, int column, Object value) {
        if (column == 4 && value instanceof Boolean) {
            boolean isChecked = (Boolean) value;
            if (node instanceof DefaultMutableTreeNode) {
                Object data = ((DefaultMutableTreeNode) node).getUserObject();
                if (data instanceof ApiGroupWrapper) {
                    ((ApiGroupWrapper) data).isChecked = isChecked;
                    setChildrenChecked(node, isChecked);
                } else if (data instanceof ApiInfoWrapper) {
                    ((ApiInfoWrapper) data).isChecked = isChecked;
                    updateParentCheckState(node);
                }

                // Notify the table that data has changed. In TreeTableModel we typically just
                // fireTableDataChanged or fire tree events.
                // But TreeTableModel usually listens to TreeModel events. We can just fire tree
                // node changed.
                // However, since we might modify multiple nodes (children), firing table data
                // changed is safest to update the view.
                if (isFiltering()) {
                    refreshTree();
                } else {
                    fireTableDataChanged();
                }
            }
        }
    }

    private void setChildrenChecked(TreeNode parent, boolean checked) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            TreeNode child = parent.getChildAt(i);
            if (child instanceof DefaultMutableTreeNode) {
                Object data = ((DefaultMutableTreeNode) child).getUserObject();
                if (data instanceof ApiInfoWrapper) {
                    ((ApiInfoWrapper) data).isChecked = checked;
                }
            }
            setChildrenChecked(child, checked);
        }
    }

    private void updateParentCheckState(TreeNode child) {
        TreeNode parent = child.getParent();
        if (parent instanceof DefaultMutableTreeNode) {
            Object data = ((DefaultMutableTreeNode) parent).getUserObject();
            if (data instanceof ApiGroupWrapper) {
                boolean allChecked = true;
                for (int i = 0; i < parent.getChildCount(); i++) {
                    TreeNode sibling = parent.getChildAt(i);
                    if (sibling instanceof DefaultMutableTreeNode) {
                        Object siblingData = ((DefaultMutableTreeNode) sibling).getUserObject();
                        if (siblingData instanceof ApiInfoWrapper) {
                            if (!((ApiInfoWrapper) siblingData).isChecked) {
                                allChecked = false;
                                break;
                            }
                        }
                    }
                }
                ((ApiGroupWrapper) data).isChecked = allChecked;
            }
        }
    }

    @Override
    protected TableColumnModel createTableColumnModel() {
        DefaultTableColumnModel model = new DefaultTableColumnModel();

        TableColumn col0 = new TableColumn(0);
        col0.setHeaderValue("Group");
        col0.setPreferredWidth(220);
        model.addColumn(col0);

        TableColumn col2 = new TableColumn(2);
        col2.setHeaderValue("Method");
        col2.setPreferredWidth(80);
        col2.setMaxWidth(80);
        model.addColumn(col2);

        TableColumn col1 = new TableColumn(1);
        col1.setHeaderValue("API Path");
        col1.setPreferredWidth(320);
        model.addColumn(col1);

        TableColumn col5 = new TableColumn(5);
        col5.setHeaderValue("Source File");
        col5.setPreferredWidth(360);
        model.addColumn(col5);

        TableColumn col3 = new TableColumn(3);
        col3.setHeaderValue("Summary");
        col3.setPreferredWidth(250);
        model.addColumn(col3);

        TableColumn col4 = new TableColumn(4);
        col4.setHeaderValue("Selected");
        col4.setPreferredWidth(80);
        col4.setMaxWidth(80);
        model.addColumn(col4);

        return model;
    }

    /**
     * Applies all column filters together. Empty text and {@code null} selections
     * match every value.
     */
    public void applyFilters(String group, String path, String method, String summary, Boolean selected) {
        applyFilters(group, "", path, method, summary, selected);
    }

    /**
     * Applies all column filters, including the source file shown on parent rows.
     */
    public void applyFilters(String group, String sourceFile, String path, String method, String summary,
            Boolean selected) {
        String groupFilter = normalize(group);
        String sourceFileFilter = normalize(sourceFile);
        String pathFilter = normalize(path);
        String methodFilter = normalize(method);
        String summaryFilter = normalize(summary);
        boolean active = !groupFilter.isEmpty() || !sourceFileFilter.isEmpty() || !pathFilter.isEmpty()
                || !methodFilter.isEmpty()
                || !summaryFilter.isEmpty() || selected != null;
        if (!active) {
            clearNodeFilter();
            return;
        }

        for (int index = 0; index < rootNode.getChildCount(); index++) {
            expandNode(rootNode.getChildAt(index));
        }
        setNodeFilter(node -> !matchesNode(node, groupFilter, sourceFileFilter, pathFilter, methodFilter,
                summaryFilter, selected));
    }

    private boolean matchesNode(TreeNode node, String group, String sourceFile, String path, String method,
            String summary, Boolean selected) {
        if (!(node instanceof DefaultMutableTreeNode mutableNode)) {
            return true;
        }
        Object data = mutableNode.getUserObject();
        if (data instanceof ApiInfoWrapper apiInfo) {
            return matchesApi(apiInfo, group, sourceFile, path, method, summary, selected);
        }
        if (data instanceof ApiGroupWrapper groupInfo) {
            if (matchesGroup(groupInfo, group, sourceFile, path, method, summary, selected)) {
                return true;
            }
            for (int index = 0; index < node.getChildCount(); index++) {
                TreeNode child = node.getChildAt(index);
                if (child instanceof DefaultMutableTreeNode childNode
                        && childNode.getUserObject() instanceof ApiInfoWrapper apiInfo
                        && matchesApi(apiInfo, group, sourceFile, path, method, summary, selected)) {
                    return true;
                }
            }
            return false;
        }
        return true;
    }

    private boolean matchesGroup(ApiGroupWrapper wrapper, String group, String sourceFile, String path, String method,
            String summary, Boolean selected) {
        return contains(wrapper.group.getDisplayName(), group)
                && contains(wrapper.group.getSourceFile(), sourceFile)
                && contains(wrapper.group.getBasePath(), path)
                && method.isEmpty()
                && contains(wrapper.group.getDescription(), summary)
                && (selected == null || selected == wrapper.isChecked);
    }

    private boolean matchesApi(ApiInfoWrapper wrapper, String group, String sourceFile, String path, String method,
            String summary, Boolean selected) {
        String groupValue = wrapper.group == null ? "" : wrapper.group.getDisplayName();
        String sourceFileValue = wrapper.group == null ? "" : wrapper.group.getSourceFile();
        return contains(groupValue, group)
                && contains(sourceFileValue, sourceFile)
                && contains(wrapper.api.getPath(), path)
                && contains(wrapper.api.getMethod(), method)
                && contains(wrapper.api.getSummary(), summary)
                && (selected == null || selected == wrapper.isChecked);
    }

    private static boolean contains(String value, String filter) {
        return filter.isEmpty() || normalize(value).contains(filter);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    public static class ApiGroupWrapper {
        public ApiGroup group;
        public boolean isChecked = true;

        public ApiGroupWrapper(ApiGroup group) {
            this.group = group;
        }
    }

    public static class ApiInfoWrapper {
        public WebApiInfo api;
        public ApiGroup group;
        public boolean isChecked = true;

        public ApiInfoWrapper(WebApiInfo api) {
            this(api, null);
        }

        public ApiInfoWrapper(WebApiInfo api, ApiGroup group) {
            this.api = api;
            this.group = group;
        }
    }
}
