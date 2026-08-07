package com.example.apidoc.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request payload used when creating a user.
 */
@Schema(description = "Payload for creating a user.")
public class UserCreateRequest {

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
