package com.example.apidoc.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response payload returned by the demo endpoints.
 */
@Schema(description = "User returned by the demo APIs.")
public class UserResponse {

    /** Unique identifier. */
    @Schema(description = "Unique identifier.", example = "1001")
    private Long id;

    /** Login name. */
    @Schema(description = "Login name.", example = "alice")
    private String username;

    /** Display name. */
    @Schema(description = "Display name.", example = "Alice Lee")
    private String displayName;

    /** Email address. */
    @Schema(description = "Email address.", example = "alice@example.com")
    private String email;

    /** Account status. */
    @Schema(description = "Account status.", example = "ACTIVE")
    private String status;

    public UserResponse() {
    }

    public UserResponse(Long id, String username, String displayName, String email, String status) {
        this.id = id;
        this.username = username;
        this.displayName = displayName;
        this.email = email;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
