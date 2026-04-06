package org.assistant.tools.mybatis;

import org.apache.ibatis.mapping.SqlSource;
import org.apache.ibatis.parsing.XNode;
import org.apache.ibatis.parsing.XPathParser;
import org.apache.ibatis.scripting.xmltags.XMLScriptBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class SqlNodeParamParserTest {

	private SqlSource createSqlSource(String xmlScript) {
		Configuration configuration = new Configuration();
		XPathParser parser = new XPathParser("<script>" + xmlScript + "</script>");
		XNode scriptNode = parser.evalNode("/script");
		XMLScriptBuilder builder = new XMLScriptBuilder(configuration, scriptNode);
		return builder.parseScriptNode();
	}

	@Test
	void testBasicParamParsing() {
		String script = "SELECT * FROM user WHERE id = #{userId,jdbcType=INTEGER} " +
										"<if test='user.tags.isEmpty()'> AND name LIKE #{likeName} AND age = #{user.age} </if>";
		SqlSource sqlSource = createSqlSource(script);

		SqlNodeParamParser parser = new SqlNodeParamParser();
		List<ParamNode> flatList = parser.parseToFlatParamNodeList(sqlSource);

		assertFalse(flatList.isEmpty());
		Set<String> keys = flatList.stream().map(ParamNode::getKey).collect(Collectors.toSet());
		assertTrue(keys.contains("userId"), "Expected userId in keys: " + keys);
		assertTrue(keys.contains("user.tags.isEmpty"), "Expected user.tags.isEmpty in keys: " + keys);
		assertTrue(keys.contains("likeName"), "Expected likeName in keys: " + keys);
		assertTrue(keys.contains("user.age"), "Expected user.age in keys: " + keys);

		List<ParamNode> treeNodes = parser.convertFlatListToTree(flatList);
		assertFalse(treeNodes.isEmpty());

		// treeNodes should have root elements like "user", "userId", "likeName"
		Set<String> rootKeys = treeNodes.stream().map(ParamNode::getKey).collect(Collectors.toSet());
		assertTrue(rootKeys.contains("user"));
		assertTrue(rootKeys.contains("userId"));
		assertTrue(rootKeys.contains("likeName"));
	}

	@Test
	void testSimpleForEachTag() {
		String script = "SELECT * FROM users WHERE id IN " +
										"<foreach collection='userIds' item='item' open='(' close=')' separator=','>#{item}</foreach>";
		SqlSource sqlSource = createSqlSource(script);

		SqlNodeParamParser parser = new SqlNodeParamParser();
		List<ParamNode> flatList = parser.parseToFlatParamNodeList(sqlSource);

		// Simple foreach should extract just the collection name
		assertEquals(1, flatList.size());
		assertEquals("userIds", flatList.get(0).getKey());
		assertEquals("COLLECTION", flatList.get(0).getDataType());
	}

	@Test
	void testObjectForEachTag() {
		String script = "INSERT INTO users (id, name) VALUES " +
										"<foreach collection='users' item='item' separator=','>(#{item.id}, #{item.name})</foreach>";
		SqlSource sqlSource = createSqlSource(script);

		SqlNodeParamParser parser = new SqlNodeParamParser();
		List<ParamNode> flatList = parser.parseToFlatParamNodeList(sqlSource);

		assertEquals(2, flatList.size());

		Set<String> keys = flatList.stream().map(ParamNode::getKey).collect(Collectors.toSet());

		// Expected behavior based on current SqlNodeParamParser implementation
		assertTrue(keys.contains("users[0].id"));
		assertTrue(keys.contains("users[0].name"));
	}

	@Test
	void testObjectForEachTagWithCustomItemName() {
		String script = "INSERT INTO users (id, name) VALUES " +
										"<foreach collection='users' item='user' separator=','>(#{user.id}, #{user.name})</foreach>";
		SqlSource sqlSource = createSqlSource(script);

		SqlNodeParamParser parser = new SqlNodeParamParser();
		List<ParamNode> flatList = parser.parseToFlatParamNodeList(sqlSource);

		assertEquals(2, flatList.size());
		Set<String> keys = flatList.stream().map(ParamNode::getKey).collect(Collectors.toSet());

		// According to the new logic:
		// "user.id".substring("user".length()) is ".id".
		assertTrue(keys.contains("users[0].id"));
		assertTrue(keys.contains("users[0].name"));
	}

	@Test
	void testDeeplyNestedObjectForEachTag() {
		String script = "INSERT INTO users (id, city) VALUES " +
										"<foreach collection='users' item='item' separator=','>(#{item.id}, #{item.address.city.name})</foreach>";
		SqlSource sqlSource = createSqlSource(script);

		SqlNodeParamParser parser = new SqlNodeParamParser();
		List<ParamNode> flatList = parser.parseToFlatParamNodeList(sqlSource);

		assertEquals(2, flatList.size());
		Set<String> keys = flatList.stream().map(ParamNode::getKey).collect(Collectors.toSet());

		// Expected behavior: replace "item" with "" -> ".id" and ".address.city.name"
		assertTrue(keys.contains("users[0].id"));
		assertTrue(keys.contains("users[0].address.city.name"));
	}

	@Test
	void testDeeplyNestedObjectForEachTagWithCustomItemName() {
		String script = "INSERT INTO users (id, city) VALUES " +
										"<foreach collection='users' item='user' separator=','>(#{user.id}, #{user.address.city.name})</foreach>";
		SqlSource sqlSource = createSqlSource(script);

		SqlNodeParamParser parser = new SqlNodeParamParser();
		List<ParamNode> flatList = parser.parseToFlatParamNodeList(sqlSource);

		assertEquals(2, flatList.size());
		Set<String> keys = flatList.stream().map(ParamNode::getKey).collect(Collectors.toSet());

		// OGNL behavior
		assertTrue(keys.contains("users[0].id"));
		assertTrue(keys.contains("users[0].address.city.name"));

	}

	@Test
	void testPrimitiveCollectionWithWhenCondition() {
		String script = "SELECT * FROM template WHERE " +
										"<choose><when test='ids != null and ids.size() != 0'>" +
										"template_id IN " +
										"<foreach close=')' collection='ids' item='id' open='(' separator=','>#{id}</foreach></when></choose>";
		SqlSource sqlSource = createSqlSource(script);

		SqlNodeParamParser parser = new SqlNodeParamParser();
		List<ParamNode> flatList = parser.parseToFlatParamNodeList(sqlSource);

		List<ParamNode> treeNodes = parser.convertFlatListToTree(flatList);

		// Find the node corresponding to "ids"
		ParamNode idsNode = treeNodes.stream()
			.filter(n -> "ids".equals(n.getKey()))
			.findFirst()
			.orElseThrow(() -> new AssertionError("Missing 'ids' node"));

		// What is its datatype and componentType?
		// Currently ParamNode only has dataType (String).
		// Let's assert its type is COLLECTION.
		assertEquals(ParamDataType.COLLECTION.name(), idsNode.getDataType());

		// We can't directly check componentType from ParamNode because ParamNode doesn't store componentType currently!
		// Wait, does ParamNode store componentType?
	}
}
