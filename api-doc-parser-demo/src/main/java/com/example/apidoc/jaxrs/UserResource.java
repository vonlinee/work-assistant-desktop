package com.example.apidoc.jaxrs;

import com.example.apidoc.dto.UserCreateRequest;
import com.example.apidoc.dto.UserPatchRequest;
import com.example.apidoc.dto.UserResponse;
import com.example.apidoc.dto.UserUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.CookieParam;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

/**
 * JAX-RS demo resource used to exercise endpoint parsing.
 */
@Path("/jaxrs/users")
@Consumes("application/json")
@Produces("application/json")
@Tag(name = "JAX-RS users", description = "JAX-RS endpoints for parser tests")
public class UserResource {

    /**
     * List users with a filter bean.
     *
     * @param query grouped filter parameters
     * @param page requested page number
     * @param size page size
     * @param keyword optional keyword
     * @param traceId trace identifier from a header
     * @param sessionId session identifier from a cookie
     * @return matched users
     */
    @GET
    @Path("/search")
    @Operation(summary = "List users", description = "Returns users for the current filter.")
    @ApiResponse(responseCode = "200", description = "List returned successfully")
    public List<UserResponse> listUsers(
            @BeanParam @Parameter(description = "Grouped filter bean") UserQuery query,
            @DefaultValue("0") @QueryParam("page") @Parameter(description = "Page number") int page,
            @DefaultValue("20") @QueryParam("size") @Parameter(description = "Page size") int size,
            @QueryParam("keyword") @Parameter(description = "Search keyword") String keyword,
            @HeaderParam("X-Trace-Id") @Parameter(description = "Trace id") String traceId,
            @CookieParam("sessionId") @Parameter(description = "Session id") String sessionId) {
        return List.of(
                new UserResponse(3001L, "carol", "Carol White", "carol@example.com", "ACTIVE"),
                new UserResponse(3002L, "dave", "Dave Green", "dave@example.com", "LOCKED")
        );
    }

    /**
     * Fetch a single user.
     *
     * @param id user identifier
     * @param locale optional locale header
     * @return matched user
     */
    @GET
    @Path("/{id}")
    @Operation(summary = "Get user", description = "Returns a user by id.")
    public UserResponse getUser(
            @PathParam("id") @Parameter(description = "User identifier", required = true) long id,
            @HeaderParam("Accept-Language") @Parameter(description = "Locale hint") String locale) {
        return new UserResponse(id, "carol", "Carol White", "carol@example.com", "ACTIVE");
    }

    /**
     * Create a user.
     *
     * @param request create payload
     * @return created user
     */
    @POST
    @Operation(summary = "Create user", description = "Creates a user with JAX-RS.")
    public UserResponse createUser(@Parameter(description = "Create payload", required = true) UserCreateRequest request) {
        return new UserResponse(4001L, request.getUsername(), request.getDisplayName(), request.getEmail(), request.getStatus());
    }

    /**
     * Replace a user.
     *
     * @param id user identifier
     * @param request update payload
     * @return updated user
     */
    @PUT
    @Path("/{id}")
    @Operation(summary = "Replace user", description = "Replaces the full user record.")
    public UserResponse replaceUser(
            @PathParam("id") @Parameter(description = "User identifier", required = true) long id,
            @Parameter(description = "Update payload", required = true) UserUpdateRequest request) {
        return new UserResponse(id, "carol", request.getDisplayName(), request.getEmail(), request.getStatus());
    }

    /**
     * Partially update a user.
     *
     * @param id user identifier
     * @param request patch payload
     * @return patched user
     */
    @PATCH
    @Path("/{id}")
    @Operation(summary = "Patch user", description = "Applies a partial update.")
    public UserResponse patchUser(
            @PathParam("id") @Parameter(description = "User identifier", required = true) long id,
            @Parameter(description = "Patch payload", required = true) UserPatchRequest request) {
        return new UserResponse(id, "carol", request.getDisplayName(), request.getEmail(), "ACTIVE");
    }

    /**
     * Delete a user.
     *
     * @param id user identifier
     */
    @DELETE
    @Path("/{id}")
    @Operation(summary = "Delete user", description = "Deletes a user by id.")
    public void deleteUser(@PathParam("id") @Parameter(description = "User identifier", required = true) long id) {
    }
}

