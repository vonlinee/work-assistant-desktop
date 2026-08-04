package org.assistant.tools.doc.parser;

import java.nio.file.Path;

/**
 * Receives progress updates while source files are parsed.
 */
@FunctionalInterface
public interface ScanProgressListener {

    void onFileParsed(int parsedFiles, int totalFiles, Path file);
}
