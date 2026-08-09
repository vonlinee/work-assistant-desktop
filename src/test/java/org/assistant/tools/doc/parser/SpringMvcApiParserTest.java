package org.assistant.tools.doc.parser;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ast.CompilationUnit;
import org.assistant.tools.doc.ApiGroup;
import org.assistant.tools.doc.ApiParam;
import org.assistant.tools.doc.ParamLocation;
import org.assistant.tools.doc.WebApiInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SpringMvcApiParserTest {

    private SpringMvcApiParser parser;
    private JavaParser javaParser;

    @BeforeEach
    void setUp() {
        parser = new SpringMvcApiParser();
        javaParser = new JavaParser();
    }

    @Test
    void testSupportsSpringController() {
        String source = """
                package com.example;
                import org.springframework.web.bind.annotation.RestController;

                @RestController
                public class UserController {
                }
                """;
        CompilationUnit cu = parse(source);
        assertTrue(parser.supports(cu));
    }

    @Test
    void testDoesNotSupportPlainClass() {
        String source = """
                package com.example;
                public class UserService {
                }
                """;
        CompilationUnit cu = parse(source);
        assertFalse(parser.supports(cu));
    }

    @Test
    void testParseGetMapping() {
        String source = """
                package com.example;
                import org.springframework.web.bind.annotation.*;

                @RestController
                @RequestMapping("/api/users")
                public class UserController {

                	/**
                	 * Get all users
                	 * @param page page number
                	 */
                	@GetMapping
                	public List<User> getUsers(@RequestParam int page) {
                		return null;
                	}
                }
                """;
        CompilationUnit cu = parse(source);
        List<ApiGroup> groups = parser.parse(cu);

        assertEquals(1, groups.size());
        ApiGroup group = groups.get(0);
        assertEquals("UserController", group.getName());
        assertEquals("/api/users", group.getBasePath());

        assertEquals(1, group.getApis().size());
        WebApiInfo api = group.getApis().get(0);
        assertEquals("GET", api.getMethod());
        assertEquals("/api/users", api.getPath());
        assertEquals("Get all users", api.getSummary());
        assertEquals("getUsers", api.getMethodName());

        assertEquals(1, api.getParams().size());
        ApiParam param = api.getParams().get(0);
        assertEquals("page", param.getName());
        assertEquals("int", param.getDataType());
        assertEquals(ParamLocation.QUERY, param.getIn());
        assertEquals("page number", param.getDescription());
    }

    @Test
    void usesOpenApiTagAsGroupDisplayMetadata() {
        String source = """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import io.swagger.v3.oas.annotations.tags.Tag;

                @RestController
                @Tag(name = "User management", description = "Operations for application users")
                public class UserController {
                    @GetMapping("/users")
                    public String list() { return ""; }
                }
                """;

        ApiGroup group = parser.parse(parse(source)).get(0);

        assertEquals("UserController", group.getName());
        assertEquals("User management", group.getDisplayName());
        assertEquals("Operations for application users", group.getDescription());
    }

    @Test
    void testParsePostMappingWithRequestBody() {
        String source = """
                package com.example;
                import org.springframework.web.bind.annotation.*;

                @RestController
                @RequestMapping("/api")
                public class OrderController {

                	@PostMapping(value = "/orders", consumes = "application/json", produces = "application/json")
                	public Order createOrder(@RequestBody OrderDto dto) {
                		return null;
                	}
                }
                """;
        CompilationUnit cu = parse(source);
        List<ApiGroup> groups = parser.parse(cu);

        assertEquals(1, groups.size());
        WebApiInfo api = groups.get(0).getApis().get(0);
        assertEquals("POST", api.getMethod());
        assertEquals("/api/orders", api.getPath());
        assertEquals(List.of("application/json"), api.getConsumes());
        assertEquals(List.of("application/json"), api.getProduces());

        ApiParam bodyParam = api.getParams().get(0);
        assertEquals(ParamLocation.BODY, bodyParam.getIn());
        assertEquals("OrderDto", bodyParam.getDataType());
    }

    @Test
    void testParsePathVariable() {
        String source = """
                package com.example;
                import org.springframework.web.bind.annotation.*;

                @RestController
                @RequestMapping("/api/users")
                public class UserController {

                	@GetMapping("/{id}")
                	public User getUser(@PathVariable Long id) {
                		return null;
                	}

                	@DeleteMapping("/{id}")
                	public void deleteUser(@PathVariable("id") Long userId) {
                	}
                }
                """;
        CompilationUnit cu = parse(source);
        List<ApiGroup> groups = parser.parse(cu);

        assertEquals(1, groups.size());
        assertEquals(2, groups.get(0).getApis().size());

        WebApiInfo getApi = groups.get(0).getApis().get(0);
        assertEquals("GET", getApi.getMethod());
        assertEquals("/api/users/{id}", getApi.getPath());
        ApiParam pathParam = getApi.getParams().get(0);
        assertEquals(ParamLocation.PATH, pathParam.getIn());
        assertTrue(pathParam.isRequired());

        WebApiInfo deleteApi = groups.get(0).getApis().get(1);
        assertEquals("DELETE", deleteApi.getMethod());
        assertEquals("id", deleteApi.getParams().get(0).getName());
    }

    @Test
    void testParseDeprecatedEndpoint() {
        String source = """
                package com.example;
                import org.springframework.web.bind.annotation.*;

                @RestController
                public class LegacyController {

                	@Deprecated
                	@GetMapping("/old")
                	public String oldEndpoint() {
                		return "";
                	}
                }
                """;
        CompilationUnit cu = parse(source);
        List<ApiGroup> groups = parser.parse(cu);
        assertTrue(groups.get(0).getApis().get(0).isDeprecated());
    }

    @Test
    void testParseRequestMappingWithMethod() {
        String source = """
                package com.example;
                import org.springframework.web.bind.annotation.*;

                @RestController
                public class TestController {

                	@RequestMapping(value = "/test", method = RequestMethod.PUT)
                	public void update(@RequestBody String body) {
                	}
                }
                """;
        CompilationUnit cu = parse(source);
        List<ApiGroup> groups = parser.parse(cu);
        assertEquals("PUT", groups.get(0).getApis().get(0).getMethod());
    }

    @Test
    void expandsMultipleRequestMappingMethodsAndPaths() {
        String source = """
                package com.example;
                import org.springframework.http.MediaType;
                import org.springframework.web.bind.annotation.*;

                @RestController
                @RequestMapping(value = "/api", method = {RequestMethod.POST, RequestMethod.PUT},
                        consumes = MediaType.APPLICATION_JSON_VALUE)
                class BatchController {
                    @RequestMapping(value = {"/users", "/members"})
                    String save(@RequestBody UserDto body) { return ""; }
                }
                """;

        List<WebApiInfo> apis = parser.parse(parse(source)).get(0).getApis();

        assertEquals(4, apis.size());
        assertEquals(List.of("POST", "POST", "PUT", "PUT"),
                apis.stream().map(WebApiInfo::getMethod).toList());
        assertEquals(List.of("/api/users", "/api/members", "/api/users", "/api/members"),
                apis.stream().map(WebApiInfo::getPath).toList());
        assertEquals(Set.of("application/json"), Set.copyOf(apis.get(0).getConsumes()));
        assertEquals(ParamLocation.BODY, apis.get(0).getParams().get(0).getIn());
    }

    @Test
    void supportsHttpExchangeInterfacesAndMultipartParts() {
        String source = """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.web.multipart.MultipartFile;
                import org.springframework.web.service.annotation.*;

                @HttpExchange("/files")
                interface FileApi {
                    @PostExchange("/upload")
                    String upload(@RequestPart("file") MultipartFile file,
                                  @ModelAttribute UploadForm form) { return ""; }
                }
                """;

        CompilationUnit cu = parse(source);
        assertTrue(parser.supports(cu));

        WebApiInfo api = parser.parse(cu).get(0).getApis().get(0);
        assertEquals("POST", api.getMethod());
        assertEquals("/files/upload", api.getPath());
        assertEquals(ParamLocation.FORM, api.getParams().get(0).getIn());
        assertEquals(ParamLocation.FORM, api.getParams().get(1).getIn());
    }

    @Test
    void parsesDocumentedHeadersMediaTypesAndResponses() {
        String source = """
                package com.example;
                import org.springframework.http.MediaType;
                import org.springframework.web.bind.annotation.*;
                import io.swagger.v3.oas.annotations.*;
                import io.swagger.v3.oas.annotations.headers.Header;
                import io.swagger.v3.oas.annotations.media.*;
                import io.swagger.v3.oas.annotations.responses.*;

                @RestController
                @RequestMapping(value = "/users", consumes = MediaType.APPLICATION_JSON_VALUE)
                class UserController {
                    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
                    @Operation(summary = "Get a user", description = "Returns one user")
                    @ApiResponse(responseCode = "200", description = "Found",
                        headers = @Header(name = "X-Trace-Id", description = "Trace identifier",
                            schema = @Schema(type = "string")),
                        content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = UserDto.class)))
                    UserDto get(
                        @PathVariable String id,
                        @RequestHeader(name = "X-Tenant", required = true)
                        @Parameter(description = "Tenant identifier", example = "acme") String tenant) {
                        return null;
                    }
                }
                """;

        WebApiInfo api = parser.parse(parse(source)).get(0).getApis().get(0);

        assertEquals("Get a user", api.getSummary());
        assertEquals(List.of("application/json"), api.getConsumes());
        assertEquals(List.of("application/json"), api.getProduces());
        ApiParam header = api.getParamsByLocation(ParamLocation.HEADER).get(0);
        assertEquals("X-Tenant", header.getName());
        assertTrue(header.isRequired());
        assertEquals("Tenant identifier", header.getDescription());
        assertEquals("acme", header.getExample());
        assertEquals(1, api.getResponses().size());
        assertEquals("200", api.getResponses().get(0).getStatusCode());
        assertEquals("UserDto", api.getResponses().get(0).getDataType());
        assertEquals("X-Trace-Id", api.getResponses().get(0).getHeaders().get(0).getName());
        assertEquals("String", api.getResponses().get(0).getHeaders().get(0).getDataType());
    }

    @Test
    void parsesSwaggerImplicitRequestHeader() {
        String source = """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import io.swagger.annotations.*;

                @RestController
                class ReportController {
                    @GetMapping("/reports")
                    @ApiImplicitParam(name = "X-Region", value = "Region code", paramType = "header",
                        dataType = "String", required = true, example = "eu")
                    String list() { return ""; }
                }
                """;

        ApiParam header = parser.parse(parse(source)).get(0).getApis().get(0)
                .getParamsByLocation(ParamLocation.HEADER).get(0);

        assertEquals("X-Region", header.getName());
        assertEquals("Region code", header.getDescription());
        assertTrue(header.isRequired());
    }

    private CompilationUnit parse(String source) {
        ParseResult<CompilationUnit> result = javaParser.parse(source);
        assertTrue(result.isSuccessful(), "Parse failed: " + result.getProblems());
        return result.getResult().orElseThrow();
    }
}
