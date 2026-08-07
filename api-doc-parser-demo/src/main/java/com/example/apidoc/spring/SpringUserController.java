package com.example.apidoc.spring;

import com.example.apidoc.dto.UserCreateRequest;
import com.example.apidoc.dto.UserPatchRequest;
import com.example.apidoc.dto.UserResponse;
import com.example.apidoc.dto.UserUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Spring MVC demo controller used to exercise HTTP endpoint parsing.
 */
@RestController
@RequestMapping(path = "/spring/users", produces = "application/json")
@Tag(name = "Spring users", description = "Spring MVC endpoints for parser tests")
public class SpringUserController {

    /**
     * List users with a simple filter.
     *
     * @param page requested page number
     * @param size page size
     * @param keyword optional search keyword
     * @param traceId trace identifier from a request header
     * @param sessionId session identifier from a cookie
     * @return matched users
     */
    @GetMapping
    @Operation(summary = "List users", description = "Returns a paged user list.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "List returned successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid paging arguments")
    })
    public List<UserResponse> listUsers(
            @RequestParam(defaultValue = "0") @Parameter(description = "Page number") int page,
            @RequestParam(defaultValue = "20") @Parameter(description = "Page size") int size,
            @RequestParam(required = false) @Parameter(description = "Search keyword") String keyword,
            @RequestHeader(name = "X-Trace-Id", required = false) @Parameter(description = "Trace id") String traceId,
            @CookieValue(name = "sessionId", required = false) @Parameter(description = "Session id") String sessionId) {
        return List.of(
                new UserResponse(1001L, "alice", "Alice Lee", "alice@example.com", "ACTIVE"),
                new UserResponse(1002L, "bob", "Bob Stone", "bob@example.com", "LOCKED")
        );
    }

    /**
     * Fetch a single user.
     *
     * @param id user identifier
     * @param locale locale hint from a header
     * @return matched user
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get user", description = "Returns one user by id.")
    @ApiResponse(responseCode = "200", description = "User found")
    public UserResponse getUser(
            @PathVariable("id") @Parameter(description = "User identifier", required = true) Long id,
            @RequestHeader(name = "Accept-Language", required = false) @Parameter(description = "Locale hint") String locale) {
        return new UserResponse(id, "alice", "Alice Lee", "alice@example.com", "ACTIVE");
    }

    /**
     * Create a user.
     *
     * @param request create request body
     * @param source source channel header
     * @return created user
     */
    @PostMapping(consumes = "application/json")
    @Operation(summary = "Create user", description = "Creates a new user.")
    @ApiResponse(responseCode = "201", description = "User created")
    public UserResponse createUser(
            @RequestBody @Parameter(description = "Create payload", required = true) UserCreateRequest request,
            @RequestHeader(name = "X-Source", required = false) @Parameter(description = "Source channel") String source) {
        return new UserResponse(2001L, request.getUsername(), request.getDisplayName(), request.getEmail(), request.getStatus());
    }

    /**
     * Replace an existing user.
     *
     * @param id user identifier
     * @param request update request body
     * @return updated user
     */
    @PutMapping(path = "/{id}", consumes = "application/json")
    @Operation(summary = "Replace user", description = "Replaces the full user record.")
    public UserResponse replaceUser(
            @PathVariable("id") @Parameter(description = "User identifier", required = true) Long id,
            @RequestBody @Parameter(description = "Update payload", required = true) UserUpdateRequest request) {
        return new UserResponse(id, "alice", request.getDisplayName(), request.getEmail(), request.getStatus());
    }

    /**
     * Partially update an existing user.
     *
     * @param id user identifier
     * @param request patch request body
     * @return patched user
     */
    @PatchMapping(path = "/{id}", consumes = "application/json")
    @Operation(summary = "Patch user", description = "Applies a partial update to a user.")
    public UserResponse patchUser(
            @PathVariable("id") @Parameter(description = "User identifier", required = true) Long id,
            @RequestBody @Parameter(description = "Patch payload", required = true) UserPatchRequest request) {
        return new UserResponse(id, "alice", request.getDisplayName(), request.getEmail(), "ACTIVE");
    }

    /**
     * Delete a user.
     *
     * @param id user identifier
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete user", description = "Removes a user by id.")
    public void deleteUser(@PathVariable("id") @Parameter(description = "User identifier", required = true) Long id) {
    }

    /**
     * Legacy endpoint kept for parser coverage.
     *
     * @param id user identifier
     * @return user snapshot
     */
    @Deprecated
    @GetMapping("/legacy/{id}")
    @Operation(summary = "Legacy get user", description = "Deprecated example endpoint.")
    public UserResponse getLegacyUser(@PathVariable("id") @Parameter(description = "User identifier", required = true) Long id) {
        return new UserResponse(id, "legacy", "Legacy User", "legacy@example.com", "DEPRECATED");
    }
}

