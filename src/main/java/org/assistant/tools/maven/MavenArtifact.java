package org.assistant.tools.maven;

import lombok.Getter;
import lombok.Setter;

/**
 * Represents a Maven artifact found in the local repository.
 */
@Setter
@Getter
public class MavenArtifact {

    private String groupId;
    private String artifactId;
    private String version;
    private String packaging; // jar, pom, war, etc.
    private String jarPath; // absolute path to the jar file (may be null for pom-only)
    private long sizeBytes;

    public MavenArtifact() {
    }

    public MavenArtifact(String groupId, String artifactId, String version, String packaging) {
        this.groupId = groupId;
        this.artifactId = artifactId;
        this.version = version;
        this.packaging = packaging;
    }

    // ---- Coordinate helpers ----

    /** Returns canonical Maven coordinate: groupId:artifactId:version */
    public String toMavenCoordinate() {
        return groupId + ":" + artifactId + ":" + version;
    }

    /** Returns Maven XML dependency snippet */
    public String toMavenXml() {
        return "<dependency>\n" +
                "    <groupId>" + groupId + "</groupId>\n" +
                "    <artifactId>" + artifactId + "</artifactId>\n" +
                "    <version>" + version + "</version>\n" +
                "</dependency>";
    }

    /** Returns Gradle (Groovy DSL) dependency string */
    public String toGradleGroovy() {
        return "implementation '" + groupId + ":" + artifactId + ":" + version + "'";
    }

    /** Returns Gradle (Kotlin DSL) dependency string */
    public String toGradleKotlin() {
        return "implementation(\"" + groupId + ":" + artifactId + ":" + version + "\")";
    }

    /** Returns Gradle short notation */
    public String toGradleShort() {
        return groupId + ":" + artifactId + ":" + version;
    }

    // ---- Parsing ----

    /**
     * Parses a Maven coordinate string (groupId:artifactId:version or
     * groupId:artifactId).
     */
    public static MavenArtifact fromMavenCoordinate(String coord) {
        if (coord == null)
            return null;
        String[] parts = coord.trim().split(":");
        MavenArtifact a = new MavenArtifact();
        if (parts.length >= 2) {
            a.setGroupId(parts[0].trim());
            a.setArtifactId(parts[1].trim());
        }
        if (parts.length >= 3) {
            a.setVersion(parts[2].trim());
        }
        return a;
    }

    // ---- Getters & setters ----

	@Override
    public String toString() {
        return toMavenCoordinate();
    }
}
