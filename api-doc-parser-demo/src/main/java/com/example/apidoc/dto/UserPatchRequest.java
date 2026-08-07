package com.example.apidoc.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Partial update payload used by PATCH endpoints.
 */
@Schema(description = "Payload for patching a user.")
public class UserPatchRequest {

    /** Optional display name. */
    @Schema(description = "Optional display name.", example = "A. Lee")
    private String displayName;

    /** Optional email address. */
    @Schema(description = "Optional email address.", example = "a.lee@example.com")
    private String email;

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
}
