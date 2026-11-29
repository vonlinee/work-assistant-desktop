package org.assistant.tools.doc.parser;

import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MemberValuePair;
import org.assistant.tools.doc.ApiGroup;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Extracts API group display metadata from Swagger, OpenAPI, and Javadoc.
 */
final class ApiGroupMetadataExtractor {

    private ApiGroupMetadataExtractor() {
    }

    static void apply(ClassOrInterfaceDeclaration clazz, ApiGroup group) {
        group.setName(clazz.getNameAsString());
        group.setDisplayName(firstNonBlank(
                annotationValue(clazz, "Tag", "name"),
                annotationValue(clazz, "Api", "tags"),
                annotationValue(clazz, "Api", "value"),
                annotationValue(clazz, "ApiModel", "value"),
                clazz.getNameAsString()));
        group.setDescription(firstNonBlank(
                annotationValue(clazz, "Tag", "description"),
                annotationValue(clazz, "Api", "description"),
                annotationValue(clazz, "ApiModel", "description"),
                clazz.getJavadoc().map(javadoc -> javadoc.getDescription().toText().trim()).orElse("")));
    }

    private static String annotationValue(ClassOrInterfaceDeclaration clazz, String annotationName,
            String attributeName) {
        Optional<AnnotationExpr> annotation = clazz.getAnnotations().stream()
                .filter(item -> annotationName.equals(item.getNameAsString()))
                .findFirst();
        if (annotation.isEmpty()) {
            return "";
        }

        AnnotationExpr value = annotation.get();
        if (value.isSingleMemberAnnotationExpr() && "value".equals(attributeName)) {
            return expressionValue(value.asSingleMemberAnnotationExpr().getMemberValue());
        }
        if (!value.isNormalAnnotationExpr()) {
            return "";
        }
        return value.asNormalAnnotationExpr().getPairs().stream()
                .filter(pair -> attributeName.equals(pair.getNameAsString()))
                .findFirst()
                .map(MemberValuePair::getValue)
                .map(ApiGroupMetadataExtractor::expressionValue)
                .orElse("");
    }

    private static String expressionValue(Expression expression) {
        if (expression.isStringLiteralExpr()) {
            return expression.asStringLiteralExpr().asString();
        }
        if (expression.isArrayInitializerExpr()) {
            return expression.asArrayInitializerExpr().getValues().stream()
                    .map(ApiGroupMetadataExtractor::expressionValue)
                    .filter(value -> !value.isBlank())
                    .findFirst()
                    .orElse("");
        }
        return expression.toString().replace("\"", "");
    }

    private static String firstNonBlank(String... values) {
        return Stream.of(values)
                .filter(value -> value != null && !value.isBlank())
                .findFirst()
                .orElse("");
    }
}
