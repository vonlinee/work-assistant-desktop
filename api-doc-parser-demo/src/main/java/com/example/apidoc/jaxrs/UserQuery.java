package com.example.apidoc.jaxrs;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.QueryParam;

/**
 * Query bean used by the JAX-RS resource.
 */
@Schema(description = "Composite query bean for JAX-RS filtering.")
public class UserQuery {

    /** Query state. */
    @Schema(description = "Query state.", example = "ACTIVE")
    @QueryParam("state")
    @DefaultValue("ACTIVE")
    public String state;

    /** Query owner. */
    @Schema(description = "Query owner.", example = "alice")
    @QueryParam("owner")
    public String owner;
}
