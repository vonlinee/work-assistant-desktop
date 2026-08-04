package org.assistant.tools.doc;

import org.junit.jupiter.api.Test;

import javax.swing.tree.DefaultMutableTreeNode;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApiTreeTableModelTest {

    @Test
    void filtersEveryColumnAndKeepsMatchingParentGroup() {
        ApiGroup users = group("User management", "/users", "GET", "List users", true);
        ApiGroup orders = group("Order management", "/orders", "POST", "Create order", false);
        users.setSourceFile("src/main/java/example/UserController.java");
        orders.setSourceFile("src/main/java/example/OrderController.java");
        DefaultMutableTreeNode root = new DefaultMutableTreeNode("APIs");
        addGroup(root, users, true);
        addGroup(root, orders, false);
        ApiTreeTableModel model = new ApiTreeTableModel(root);

        model.applyFilters("order", "", "", "", null);
        assertEquals(1, visibleApiCount(model));
        assertEquals("Order management", model.getColumnValue(model.getVisibleNodes().get(1), 0));

        model.applyFilters("", "/users", "GET", "list", Boolean.TRUE);
        assertEquals(1, visibleApiCount(model));
        assertEquals("/users", model.getColumnValue(model.getVisibleNodes().get(1), 1));
        assertEquals("GET", model.getColumnValue(model.getVisibleNodes().get(1), 2));

        model.applyFilters("", "", "", "", Boolean.FALSE);
        assertEquals(1, visibleApiCount(model));
        assertEquals("Create order", model.getColumnValue(model.getVisibleNodes().get(1), 3));

        orders.setDescription("Handles purchase workflows");
        model.applyFilters("", "", "", "purchase", null);
        assertEquals(1, model.getVisibleNodes().size());
        assertEquals("Order management", model.getColumnValue(model.getVisibleNodes().get(0), 0));

        model.applyFilters("", "OrderController.java", "", "", "", null);
        assertEquals(1, visibleApiCount(model));
        assertEquals("src/main/java/example/OrderController.java",
                model.getColumnValue(model.getVisibleNodes().get(0), 5));
        assertEquals("", model.getColumnValue(model.getVisibleNodes().get(1), 5));

        model.applyFilters("", "", "", "", null);
        assertEquals(4, model.getVisibleNodes().size());
        assertEquals(6, model.getColumnCount());
    }

    private static ApiGroup group(String displayName, String path, String method, String summary, boolean checked) {
        ApiGroup group = new ApiGroup();
        group.setName(displayName.replace(" management", "Controller"));
        group.setDisplayName(displayName);
        group.setBasePath(path);
        WebApiInfo api = new WebApiInfo();
        api.setPath(path);
        api.setMethod(method);
        api.setSummary(summary);
        group.addApi(api);
        return group;
    }

    private static void addGroup(DefaultMutableTreeNode root, ApiGroup group, boolean checked) {
        ApiTreeTableModel.ApiGroupWrapper groupWrapper = new ApiTreeTableModel.ApiGroupWrapper(group);
        groupWrapper.isChecked = checked;
        DefaultMutableTreeNode groupNode = new DefaultMutableTreeNode(groupWrapper);
        ApiTreeTableModel.ApiInfoWrapper apiWrapper = new ApiTreeTableModel.ApiInfoWrapper(group.getApis().get(0), group);
        apiWrapper.isChecked = checked;
        groupNode.add(new DefaultMutableTreeNode(apiWrapper));
        root.add(groupNode);
    }

    private static long visibleApiCount(ApiTreeTableModel model) {
        return model.getVisibleNodes().stream()
                .filter(DefaultMutableTreeNode.class::isInstance)
                .map(DefaultMutableTreeNode.class::cast)
                .map(DefaultMutableTreeNode::getUserObject)
                .filter(ApiTreeTableModel.ApiInfoWrapper.class::isInstance)
                .count();
    }
}
