package com.example.apidoc.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request payload used when updating a user.
 */
@Schema(description = "Payload for updating a user.")
public class UserUpdateRequest {

    /** Updated display name. */
    @Schema(description = "Updated display name.", example = "Alice Cooper")
    private String displayName;

    /** Updated email address. */
    @Schema(description = "Updated email address.", example = "alice.cooper@example.com")
    private String email;

    /** Updated account status. */
    @Schema(description = "Updated account status.", example = "SUSPENDED")
    private String status;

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
