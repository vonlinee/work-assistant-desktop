package org.assistant.tools.doc.parser;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MemberValuePair;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.visitor.VoidVisitorAdapter;
import com.github.javaparser.javadoc.Javadoc;
import com.github.javaparser.javadoc.JavadocBlockTag;
import org.assistant.tools.doc.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Parses Spring MVC annotations to extract API definitions.
 */
public class SpringMvcApiParser implements FrameworkApiParser {

    private static final Set<String> CONTROLLER_ANNOTATIONS = Set.of("RestController", "Controller");

    private static final Map<String, String> METHOD_MAPPING_ANNOTATIONS = Map.ofEntries(
            Map.entry("GetMapping", "GET"),
            Map.entry("PostMapping", "POST"),
            Map.entry("PutMapping", "PUT"),
            Map.entry("DeleteMapping", "DELETE"),
            Map.entry("PatchMapping", "PATCH"),
            Map.entry("GetExchange", "GET"),
            Map.entry("PostExchange", "POST"),
            Map.entry("PutExchange", "PUT"),
            Map.entry("DeleteExchange", "DELETE"),
            Map.entry("PatchExchange", "PATCH"));

    private static final Map<String, ParamLocation> PARAM_ANNOTATIONS = Map.ofEntries(
            Map.entry("RequestParam", ParamLocation.QUERY),
            Map.entry("PathVariable", ParamLocation.PATH),
            Map.entry("RequestBody", ParamLocation.BODY),
            Map.entry("RequestPart", ParamLocation.FORM),
            Map.entry("ModelAttribute", ParamLocation.FORM),
            Map.entry("RequestHeader", ParamLocation.HEADER),
            Map.entry("CookieValue", ParamLocation.COOKIE),
            Map.entry("MatrixVariable", ParamLocation.PATH));

    @Override
    public String getFrameworkName() {
        return "Spring MVC";
    }

    @Override
    public boolean supports(CompilationUnit cu) {
        for (var type : cu.findAll(ClassOrInterfaceDeclaration.class)) {
            if (isSpringEndpointType(type)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public List<ApiGroup> parse(CompilationUnit cu) {
        return parse(cu, null);
    }

    @Override
    public List<ApiGroup> parse(CompilationUnit cu, TypeResolver typeResolver) {
        List<ApiGroup> groups = new ArrayList<>();

        cu.accept(new VoidVisitorAdapter<Void>() {
            @Override
            public void visit(ClassOrInterfaceDeclaration clazz, Void arg) {
                if (!isSpringEndpointType(clazz)) {
                    super.visit(clazz, arg);
                    return;
                }

                MappingMetadata classDefaults = collectClassDefaults(clazz);

                ApiGroup group = new ApiGroup();
                ApiGroupMetadataExtractor.apply(clazz, group);
                group.setControllerClass(getFullyQualifiedName(cu, clazz));
                group.setBasePath(classDefaults.paths().isEmpty() ? "" : classDefaults.paths().get(0));

                for (MethodDeclaration method : clazz.getMethods()) {
                    List<WebApiInfo> apis = parseMethod(method, classDefaults, group.getControllerClass());
                    if (typeResolver != null) {
                        for (WebApiInfo api : apis) {
                            resolveFields(api, typeResolver);
                        }
                    }
                    apis.forEach(group::addApi);
                }

                if (!group.getApis().isEmpty()) {
                    groups.add(group);
                }

                super.visit(clazz, arg);
            }
        }, null);

        return groups;
    }

    private void resolveFields(WebApiInfo api, TypeResolver typeResolver) {
        for (ApiParam param : api.getParams()) {
            List<FieldInfo> fields = typeResolver.resolve(param.getDataType());
            if (!fields.isEmpty()) {
                param.setFields(fields);
            }
        }
        if (api.getReturnType() != null) {
            List<FieldInfo> returnFields = typeResolver.resolve(api.getReturnType());
            if (!returnFields.isEmpty()) {
                api.setReturnTypeFields(returnFields);
            }
        }
        for (ApiResponseInfo response : api.getResponses()) {
            List<FieldInfo> fields = typeResolver.resolve(response.getDataType());
            if (!fields.isEmpty()) {
                response.setFields(fields);
            } else if (response.getDataType() != null && response.getDataType().equals(api.getReturnType())) {
                response.setFields(api.getReturnTypeFields());
            }
        }
    }

    private boolean isSpringEndpointType(ClassOrInterfaceDeclaration clazz) {
        for (var ann : clazz.getAnnotations()) {
            if (CONTROLLER_ANNOTATIONS.contains(ann.getNameAsString())
                    || isTypeLevelMappingAnnotation(ann.getNameAsString())) {
                return true;
            }
        }
        for (MethodDeclaration method : clazz.getMethods()) {
            if (findEndpointAnnotation(method.getAnnotations()).isPresent()) {
                return true;
            }
        }
        return false;
    }

    private boolean isTypeLevelMappingAnnotation(String name) {
        return "RequestMapping".equals(name) || "HttpExchange".equals(name);
    }

    private MappingMetadata collectClassDefaults(ClassOrInterfaceDeclaration clazz) {
        List<String> methods = new ArrayList<>();
        List<String> paths = new ArrayList<>();
        List<String> consumes = new ArrayList<>();
        List<String> produces = new ArrayList<>();

        for (var ann : clazz.getAnnotations()) {
            if (isTypeLevelMappingAnnotation(ann.getNameAsString())) {
                mergeUnique(methods, extractHttpMethods(ann));
                mergeUnique(paths, extractPathValues(ann));
                mergeUnique(consumes, extractMediaTypes(ann, "consumes", "contentType"));
                mergeUnique(produces, extractMediaTypes(ann, "produces", "accept"));
            }
        }

        return new MappingMetadata(methods, paths, consumes, produces);
    }

    private List<WebApiInfo> parseMethod(MethodDeclaration method, MappingMetadata classDefaults, String controllerClass) {
        List<WebApiInfo> results = new ArrayList<>();
        Optional<EndpointAnnotation> endpointOpt = findEndpointAnnotation(method.getAnnotations());
        if (endpointOpt.isEmpty()) {
            return results;
        }

        EndpointAnnotation endpoint = endpointOpt.get();
        List<String> httpMethods = resolveHttpMethods(endpoint, classDefaults.methods());
        List<String> fullPaths = combinePaths(classDefaults.paths(), extractPathValues(endpoint.annotation()));
        List<String> resolvedConsumes = resolveMediaTypes(endpoint.annotation(), classDefaults.consumes(),
                "consumes", "contentType");
        List<String> resolvedProduces = resolveMediaTypes(endpoint.annotation(), classDefaults.produces(),
                "produces", "accept");

        Map<String, String> paramDocs = new HashMap<>();
        String summary = "";
        String description = "";
        if (method.getJavadoc().isPresent()) {
            Javadoc javadoc = method.getJavadoc().get();
            description = javadoc.getDescription().toText().trim();
            summary = description.isBlank() ? "" : description.split("\n")[0];
            for (JavadocBlockTag tag : javadoc.getBlockTags()) {
                if (tag.getType() == JavadocBlockTag.Type.PARAM) {
                    tag.getName().ifPresent(name -> paramDocs.put(name, tag.getContent().toText().trim()));
                }
            }
        }

        for (String httpMethod : httpMethods) {
            for (String fullPath : fullPaths) {
                WebApiInfo api = new WebApiInfo();
                api.setMethod(httpMethod);
                api.setPath(fullPath);
                api.setMethodName(method.getNameAsString());
                api.setControllerClass(controllerClass);
                api.setReturnType(method.getTypeAsString());
                api.setDeprecated(method.getAnnotationByName("Deprecated").isPresent());
                api.setSummary(summary);
                api.setDescription(description);
                api.setConsumes(new ArrayList<>(resolvedConsumes));
                api.setProduces(new ArrayList<>(resolvedProduces));

                for (Parameter param : method.getParameters()) {
                    ApiParam apiParam = parseParameter(param, paramDocs);
                    api.addParam(apiParam);
                }

                ApiAnnotationMetadataParser.enrichMethod(method, api);
                api.setConsumes(normalizeList(api.getConsumes()));
                api.setProduces(normalizeList(api.getProduces()));
                api.setTags(List.of(controllerClass.substring(controllerClass.lastIndexOf('.') + 1)));

                results.add(api);
            }
        }

        return results;
    }

    private ApiParam parseParameter(Parameter param, Map<String, String> paramDocs) {
        ApiParam apiParam = new ApiParam();
        apiParam.setName(param.getNameAsString());
        apiParam.setDataType(param.getTypeAsString());
        apiParam.setDescription(paramDocs.getOrDefault(param.getNameAsString(), ""));

        boolean annotated = false;
        for (var ann : param.getAnnotations()) {
            String annName = ann.getNameAsString();
            ParamLocation location = PARAM_ANNOTATIONS.get(annName);
            if (location != null) {
                apiParam.setIn(location);
                annotated = true;

                if (ann.isNormalAnnotationExpr()) {
                    for (MemberValuePair pair : ann.asNormalAnnotationExpr().getPairs()) {
                        switch (pair.getNameAsString()) {
                            case "value", "name" -> apiParam.setName(extractStringValue(pair.getValue()));
                            case "required" -> apiParam.setRequired(extractBooleanValue(pair.getValue()));
                            case "defaultValue" -> apiParam.setDefaultValue(extractStringValue(pair.getValue()));
                        }
                    }
                } else if (ann.isSingleMemberAnnotationExpr()) {
                    String value = extractStringValue(ann.asSingleMemberAnnotationExpr().getMemberValue());
                    if (!value.isEmpty()) {
                        apiParam.setName(value);
                    }
                }

                if (location == ParamLocation.PATH) {
                    apiParam.setRequired(true);
                }
                break;
            }
        }

        if (!annotated) {
            apiParam.setIn(ParamLocation.QUERY);
        }

        ApiAnnotationMetadataParser.enrichParameter(param, apiParam);
        return apiParam;
    }

    private Optional<EndpointAnnotation> findEndpointAnnotation(List<AnnotationExpr> annotations) {
        for (AnnotationExpr ann : annotations) {
            String name = ann.getNameAsString();
            if (METHOD_MAPPING_ANNOTATIONS.containsKey(name) || "RequestMapping".equals(name)
                    || "HttpExchange".equals(name)) {
                return Optional.of(new EndpointAnnotation(name, ann));
            }
        }
        return Optional.empty();
    }

    private List<String> resolveHttpMethods(EndpointAnnotation endpoint, List<String> classDefaults) {
        List<String> methods = extractHttpMethods(endpoint.annotation());
        if (!methods.isEmpty()) {
            return methods;
        }
        if (classDefaults != null && !classDefaults.isEmpty()) {
            return classDefaults;
        }
        return defaultMethodsFor(endpoint.name());
    }

    private List<String> defaultMethodsFor(String annotationName) {
        if ("RequestMapping".equals(annotationName) || "HttpExchange".equals(annotationName)) {
            return List.of("GET");
        }
        String method = METHOD_MAPPING_ANNOTATIONS.get(annotationName);
        return method == null ? List.of() : List.of(method);
    }

    private List<String> extractHttpMethods(AnnotationExpr ann) {
        String name = ann.getNameAsString();
        if (METHOD_MAPPING_ANNOTATIONS.containsKey(name) && !"RequestMapping".equals(name)
                && !"HttpExchange".equals(name)) {
            return List.of(METHOD_MAPPING_ANNOTATIONS.get(name));
        }
        List<String> methods = extractStringListValue(attribute(ann, "method")).stream()
                .map(this::normalizeHttpMethod)
                .filter(value -> !value.isBlank())
                .distinct()
                .toList();
        return methods;
    }

    private List<String> extractPathValues(AnnotationExpr ann) {
        List<String> result = new ArrayList<>();
        mergeUnique(result, extractStringListValue(attribute(ann, "value")));
        mergeUnique(result, extractStringListValue(attribute(ann, "path")));
        mergeUnique(result, extractStringListValue(attribute(ann, "url")));
        return result;
    }

    private List<String> extractMediaTypes(AnnotationExpr ann, String... attributeNames) {
        List<String> result = new ArrayList<>();
        for (String attributeName : attributeNames) {
            mergeUnique(result, extractStringListValue(attribute(ann, attributeName)).stream()
                    .map(ApiAnnotationMetadataParser::normalizeMediaType)
                    .toList());
        }
        return result;
    }

    private List<String> resolveMediaTypes(AnnotationExpr ann, List<String> defaults, String... attributeNames) {
        List<String> result = extractMediaTypes(ann, attributeNames);
        if (result.isEmpty()) {
            return defaults == null ? List.of() : defaults;
        }
        return result;
    }

    private Expression attribute(AnnotationExpr ann, String attributeName) {
        if (ann.isSingleMemberAnnotationExpr() && "value".equals(attributeName)) {
            return ann.asSingleMemberAnnotationExpr().getMemberValue();
        }
        if (!ann.isNormalAnnotationExpr()) {
            return null;
        }
        for (MemberValuePair pair : ann.asNormalAnnotationExpr().getPairs()) {
            if (attributeName.equals(pair.getNameAsString())) {
                return pair.getValue();
            }
        }
        return null;
    }

    private String extractStringValue(Expression expr) {
        if (expr == null) {
            return "";
        }
        if (expr.isStringLiteralExpr()) {
            return expr.asStringLiteralExpr().asString();
        }
        return expr.toString().replace("\"", "");
    }

    private boolean extractBooleanValue(Expression expr) {
        if (expr == null) {
            return false;
        }
        if (expr.isBooleanLiteralExpr()) {
            return expr.asBooleanLiteralExpr().getValue();
        }
        return Boolean.parseBoolean(expr.toString());
    }

    private String normalizeHttpMethod(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String normalized = value.trim();
        int lastDot = normalized.lastIndexOf('.');
        if (lastDot >= 0) {
            normalized = normalized.substring(lastDot + 1);
        }
        return normalized.toUpperCase(Locale.ROOT);
    }

    private List<String> extractStringListValue(Expression expr) {
        List<String> result = new ArrayList<>();
        if (expr == null) {
            return result;
        }
        if (expr.isArrayInitializerExpr()) {
            for (Expression e : expr.asArrayInitializerExpr().getValues()) {
                String value = extractStringValue(e);
                if (!value.isBlank()) {
                    result.add(value);
                }
            }
        } else {
            String value = extractStringValue(expr);
            if (!value.isBlank()) {
                result.add(value);
            }
        }
        return result;
    }

    private List<String> combinePaths(List<String> bases, List<String> paths) {
        List<String> effectiveBases = (bases == null || bases.isEmpty()) ? List.of("") : bases;
        List<String> effectivePaths = (paths == null || paths.isEmpty()) ? List.of("") : paths;
        List<String> combined = new ArrayList<>();
        for (String base : effectiveBases) {
            for (String path : effectivePaths) {
                combined.add(combinePaths(base, path));
            }
        }
        return combined;
    }

    private void mergeUnique(List<String> target, List<String> values) {
        for (String value : values) {
            if (value != null && !value.isBlank() && !target.contains(value)) {
                target.add(value);
            }
        }
    }

    private List<String> normalizeList(List<String> values) {
        List<String> result = new ArrayList<>();
        mergeUnique(result, values == null ? List.of() : values);
        return result;
    }

    private String combinePaths(String base, String path) {
        if (base == null) {
            base = "";
        }
        if (path == null) {
            path = "";
        }
        if (!base.isEmpty() && !base.startsWith("/")) {
            base = "/" + base;
        }
        if (!path.isEmpty() && !path.startsWith("/")) {
            path = "/" + path;
        }
        String combined = base + path;
        return combined.isEmpty() ? "/" : combined;
    }

    private String getFullyQualifiedName(CompilationUnit cu, ClassOrInterfaceDeclaration clazz) {
        return cu.getPackageDeclaration()
                .map(pkg -> pkg.getNameAsString() + "." + clazz.getNameAsString())
                .orElse(clazz.getNameAsString());
    }

    private record EndpointAnnotation(String name, AnnotationExpr annotation) {
    }

    private record MappingMetadata(List<String> methods, List<String> paths, List<String> consumes,
            List<String> produces) {
    }
}
