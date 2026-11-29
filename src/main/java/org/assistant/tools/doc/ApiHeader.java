package org.assistant.tools.doc;

import lombok.Getter;
import lombok.Setter;

/**
 * Describes an HTTP response header declared by API documentation annotations.
 */
@Setter
@Getter
public class ApiHeader {

    private String name;
    private String dataType;
    private String description;
    private boolean required;
    private String example;
}
