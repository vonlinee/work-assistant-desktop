package org.assistant.tools.javabean;

import lombok.Getter;
import lombok.Setter;

/**
 * Configuration for JavaBean code/mock generation behaviour.
 */
@Setter
@Getter
public class JavaBeanConfig {

    // ── Object-creation code options ──────────────────────────────────────────

    /** Use setter methods (setXxx) instead of direct field assignment. */
    private boolean useSetters = true;

    /**
     * Use builder pattern (obj.toBuilder().field(value).build()) when available.
     */
    private boolean useBuilder = false;

    /** Variable name used for the root object in generated code. */
    private String varName = "obj";

    // ── Mock data options ─────────────────────────────────────────────────────

    /** Length of randomly-generated String values. */
    private int mockStringLength = 8;

    /** Number of elements inserted into Collection/array fields. */
    private int mockCollectionSize = 2;

    /**
     * Maximum recursion depth for nested complex types.
     * Prevents infinite loops on circular references.
     */
    private int maxDepth = 5;

    /** Use random numeric values; when false, sequential 1, 2, 3 … are used. */
    private boolean randomNumbers = false;

    /**
     * Generate a null value for optional/nullable complex types beyond maxDepth.
     */
    private boolean nullBeyondMaxDepth = true;

    // ── Getters & Setters ─────────────────────────────────────────────────────

}
