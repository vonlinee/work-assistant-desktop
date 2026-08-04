package org.assistant.tools.doc.parser;

import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MemberValuePair;
import org.assistant.tools.doc.ApiHeader;
import org.assistant.tools.doc.ApiParam;
import org.assistant.tools.doc.ApiResponseInfo;
import org.assistant.tools.doc.ParamLocation;
import org.assistant.tools.doc.WebApiInfo;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Applies Swagger 2 and OpenAPI 3 documentation annotations to parsed APIs.
 */
final class ApiAnnotationMetadataParser {

    private ApiAnnotationMetadataParser() {
    }

    static void enrichMethod(MethodDeclaration method, WebApiInfo api) {
        for (AnnotationExpr annotation : method.getAnnotations()) {
            String name = simpleName(annotation);
            if ("Operation".equals(name)) {
                setIfPresent(annotation, "summary", api::setSummary);
                setIfPresent(annotation, "description", api::setDescription);
            } else if ("ApiOperation".equals(name)) {
                setIfPresent(annotation, "value", api::setSummary);
                setIfPresent(annotation, "notes", api::setDescription);
                addMediaTypes(api.getConsumes(), attribute(annotation, "consumes"));
                addMediaTypes(api.getProduces(), attribute(annotation, "produces"));
            }
        }

        for (AnnotationExpr annotation : annotationTree(method)) {
            String name = simpleName(annotation);
            if ("ApiImplicitParam".equals(name) || "Parameter".equals(name)) {
                mergeParameter(api, parseDocumentedParameter(annotation));
            } else if ("ApiResponse".equals(name)) {
                api.addResponse(parseResponse(annotation, api));
            }
        }
    }

    static void enrichParameter(Parameter parameter, ApiParam apiParam) {
        for (AnnotationExpr annotation : parameter.getAnnotations()) {
            String name = simpleName(annotation);
            if (!"Parameter".equals(name) && !"ApiParam".equals(name)) {
                continue;
            }
            String documentedName = firstNonBlank(value(annotation, "name"));
            if (!documentedName.isBlank()) {
                apiParam.setName(documentedName);
            }
            String description = "ApiParam".equals(name)
                    ? firstNonBlank(value(annotation, "value"), value(annotation, "description"))
                    : firstNonBlank(value(annotation, "description"));
            if (!description.isBlank()) {
                apiParam.setDescription(description);
            }
            setBooleanIfPresent(annotation, "required", apiParam::setRequired);
            setIfPresent(annotation, "defaultValue", apiParam::setDefaultValue);
            setIfPresent(annotation, "example", apiParam::setExample);
            ParamLocation location = parseLocation(firstNonBlank(value(annotation, "in"), value(annotation, "paramType")));
            if (location != null) {
                apiParam.setIn(location);
            }
        }
    }

    private static ApiParam parseDocumentedParameter(AnnotationExpr annotation) {
        ApiParam param = new ApiParam();
        param.setName(firstNonBlank(value(annotation, "name"), value(annotation, "value")));
        param.setDescription(firstNonBlank(value(annotation, "description"), value(annotation, "value")));
        param.setDataType(firstNonBlank(
                className(value(annotation, "dataTypeClass")),
                value(annotation, "dataType"),
                schemaType(annotation),
                "String"));
        param.setIn(Optional.ofNullable(parseLocation(
                firstNonBlank(value(annotation, "in"), value(annotation, "paramType"))))
                .orElse(ParamLocation.QUERY));
        setBooleanIfPresent(annotation, "required", param::setRequired);
        setIfPresent(annotation, "defaultValue", param::setDefaultValue);
        setIfPresent(annotation, "example", param::setExample);
        return param;
    }

    private static void mergeParameter(WebApiInfo api, ApiParam documented) {
        if (documented.getName() == null || documented.getName().isBlank()) {
            return;
        }
        ApiParam existing = api.getParams().stream()
                .filter(param -> documented.getName().equals(param.getName()))
                .findFirst()
                .orElse(null);
        if (existing == null) {
            api.addParam(documented);
            return;
        }
        if (documented.getDescription() != null && !documented.getDescription().isBlank()) {
            existing.setDescription(documented.getDescription());
        }
        if (documented.getDataType() != null && !documented.getDataType().isBlank()) {
            existing.setDataType(documented.getDataType());
        }
        existing.setIn(documented.getIn());
        existing.setRequired(existing.isRequired() || documented.isRequired());
        if (documented.getDefaultValue() != null && !documented.getDefaultValue().isBlank()) {
            existing.setDefaultValue(documented.getDefaultValue());
        }
        if (documented.getExample() != null && !documented.getExample().isBlank()) {
            existing.setExample(documented.getExample());
        }
    }

    private static ApiResponseInfo parseResponse(AnnotationExpr annotation, WebApiInfo api) {
        ApiResponseInfo response = new ApiResponseInfo();
        response.setStatusCode(firstNonBlank(value(annotation, "responseCode"), value(annotation, "code"), "200"));
        response.setDescription(firstNonBlank(value(annotation, "description"), value(annotation, "message")));
        response.setDataType(firstNonBlank(
                className(value(annotation, "response")),
                responseSchemaType(annotation),
                api.getReturnType()));

        List<String> mediaTypes = new ArrayList<>();
        for (AnnotationExpr nested : annotationTree(annotation)) {
            if ("Content".equals(simpleName(nested))) {
                addMediaTypes(mediaTypes, attribute(nested, "mediaType"));
            } else if ("Header".equals(simpleName(nested)) || "ResponseHeader".equals(simpleName(nested))) {
                response.addHeader(parseHeader(nested));
            }
        }
        response.setMediaTypes(mediaTypes.isEmpty() ? api.getProduces() : mediaTypes);
        return response;
    }

    private static ApiHeader parseHeader(AnnotationExpr annotation) {
        ApiHeader header = new ApiHeader();
        header.setName(firstNonBlank(value(annotation, "name"), value(annotation, "value")));
        header.setDescription(value(annotation, "description"));
        header.setDataType(firstNonBlank(
                className(value(annotation, "response")),
                schemaType(annotation),
                "String"));
        header.setExample(value(annotation, "example"));
        setBooleanIfPresent(annotation, "required", header::setRequired);
        return header;
    }

    private static String responseSchemaType(AnnotationExpr response) {
        for (AnnotationExpr nested : annotationTree(response)) {
            if ("Schema".equals(simpleName(nested))) {
                String implementation = className(value(nested, "implementation"));
                if (!implementation.isBlank()) {
                    return implementation;
                }
            }
        }
        for (AnnotationExpr nested : annotationTree(response)) {
            if ("Schema".equals(simpleName(nested))) {
                String type = value(nested, "type");
                if (!type.isBlank()) {
                    return normalizeSchemaType(type);
                }
            }
        }
        return "";
    }

    private static String schemaType(AnnotationExpr annotation) {
        for (AnnotationExpr nested : annotationTree(annotation)) {
            if (nested != annotation && "Schema".equals(simpleName(nested))) {
                return firstNonBlank(className(value(nested, "implementation")),
                        normalizeSchemaType(value(nested, "type")));
            }
        }
        return "";
    }

    private static List<AnnotationExpr> annotationTree(MethodDeclaration method) {
        Set<AnnotationExpr> result = new LinkedHashSet<>();
        for (AnnotationExpr annotation : method.getAnnotations()) {
            result.add(annotation);
            result.addAll(annotation.findAll(AnnotationExpr.class));
        }
        return new ArrayList<>(result);
    }

    private static List<AnnotationExpr> annotationTree(AnnotationExpr root) {
        Set<AnnotationExpr> result = new LinkedHashSet<>();
        result.add(root);
        result.addAll(root.findAll(AnnotationExpr.class));
        return new ArrayList<>(result);
    }

    private static String simpleName(AnnotationExpr annotation) {
        return annotation.getName().getIdentifier();
    }

    private static Expression attribute(AnnotationExpr annotation, String name) {
        if (annotation.isSingleMemberAnnotationExpr() && "value".equals(name)) {
            return annotation.asSingleMemberAnnotationExpr().getMemberValue();
        }
        if (!annotation.isNormalAnnotationExpr()) {
            return null;
        }
        return annotation.asNormalAnnotationExpr().getPairs().stream()
                .filter(pair -> name.equals(pair.getNameAsString()))
                .findFirst()
                .map(MemberValuePair::getValue)
                .orElse(null);
    }

    private static String value(AnnotationExpr annotation, String name) {
        return expressionValue(attribute(annotation, name));
    }

    private static String expressionValue(Expression expression) {
        if (expression == null) {
            return "";
        }
        if (expression.isStringLiteralExpr()) {
            return expression.asStringLiteralExpr().asString();
        }
        if (expression.isIntegerLiteralExpr()) {
            return expression.asIntegerLiteralExpr().asNumber().toString();
        }
        if (expression.isBooleanLiteralExpr()) {
            return String.valueOf(expression.asBooleanLiteralExpr().getValue());
        }
        if (expression.isArrayInitializerExpr()) {
            return expression.asArrayInitializerExpr().getValues().stream()
                    .map(ApiAnnotationMetadataParser::expressionValue)
                    .filter(item -> !item.isBlank())
                    .findFirst()
                    .orElse("");
        }
        return expression.toString().replace("\"", "");
    }

    private static String className(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String result = value.trim();
        if (result.endsWith(".class")) {
            result = result.substring(0, result.length() - 6);
        }
        int dot = result.lastIndexOf('.');
        return dot >= 0 ? result.substring(dot + 1) : result;
    }

    private static ParamLocation parseLocation(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.substring(value.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "QUERY" -> ParamLocation.QUERY;
            case "PATH" -> ParamLocation.PATH;
            case "HEADER" -> ParamLocation.HEADER;
            case "BODY" -> ParamLocation.BODY;
            case "FORM", "FORMDATA", "FORM_DATA" -> ParamLocation.FORM;
            case "COOKIE" -> ParamLocation.COOKIE;
            default -> null;
        };
    }

    private static String normalizeSchemaType(String value) {
        return switch (value == null ? "" : value.toLowerCase(Locale.ROOT)) {
            case "string" -> "String";
            case "integer" -> "Integer";
            case "number" -> "Double";
            case "boolean" -> "Boolean";
            case "array" -> "List";
            case "object" -> "Object";
            default -> value == null ? "" : value;
        };
    }

    private static void addMediaTypes(List<String> target, Expression expression) {
        if (expression == null) {
            return;
        }
        List<Expression> values = expression.isArrayInitializerExpr()
                ? expression.asArrayInitializerExpr().getValues()
                : List.of(expression);
        for (Expression value : values) {
            String raw = expressionValue(value);
            for (String item : raw.split(",")) {
                String mediaType = normalizeMediaType(item.trim());
                if (!mediaType.isBlank() && !target.contains(mediaType)) {
                    target.add(mediaType);
                }
            }
        }
    }

    static String normalizeMediaType(String value) {
        return switch (value) {
            case "MediaType.APPLICATION_JSON", "MediaType.APPLICATION_JSON_VALUE" -> "application/json";
            case "MediaType.APPLICATION_XML", "MediaType.APPLICATION_XML_VALUE" -> "application/xml";
            case "MediaType.TEXT_PLAIN", "MediaType.TEXT_PLAIN_VALUE" -> "text/plain";
            case "MediaType.MULTIPART_FORM_DATA", "MediaType.MULTIPART_FORM_DATA_VALUE" -> "multipart/form-data";
            default -> value;
        };
    }

    private static void setIfPresent(AnnotationExpr annotation, String attribute,
            java.util.function.Consumer<String> consumer) {
        String value = value(annotation, attribute);
        if (!value.isBlank()) {
            consumer.accept(value);
        }
    }

    private static void setBooleanIfPresent(AnnotationExpr annotation, String attribute,
            java.util.function.Consumer<Boolean> consumer) {
        String value = value(annotation, attribute);
        if (!value.isBlank()) {
            consumer.accept(Boolean.parseBoolean(value));
        }
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "";
    }
}
