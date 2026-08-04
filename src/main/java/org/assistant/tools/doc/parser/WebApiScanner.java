package org.assistant.tools.doc.parser;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ast.CompilationUnit;
import org.assistant.tools.doc.ApiDocScanConfig;
import org.assistant.tools.doc.ApiGroup;
import org.assistant.tools.doc.ApiProject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Orchestrator that scans Java source files and delegates to registered
 * {@link FrameworkApiParser} implementations.
 *
 * <h3>Extensibility</h3>
 * <p>
 * New framework support is added by:
 * </p>
 * <ol>
 * <li>Implementing {@link FrameworkApiParser}</li>
 * <li>Adding the instance to {@link #addParser(FrameworkApiParser)} or
 * the default list in {@link #getDefaultParsers()}</li>
 * </ol>
 */
public class WebApiScanner {

    private static final Logger log = LoggerFactory.getLogger(WebApiScanner.class);

    private final List<FrameworkApiParser> parsers = new ArrayList<>();

    public WebApiScanner() {
        // Register built-in parsers
        getDefaultParsers().forEach(this::addParser);
    }

    /**
     * Override or extend to provide additional parsers.
     */
    protected List<FrameworkApiParser> getDefaultParsers() {
        List<FrameworkApiParser> defaults = new ArrayList<>();
        defaults.add(new SpringMvcApiParser());
        defaults.add(new JaxRsApiParser());
        return defaults;
    }

    /**
     * Register an additional framework parser.
     */
    public void addParser(FrameworkApiParser parser) {
        this.parsers.add(parser);
    }

    /**
     * Scan a project and return all discovered API definitions.
     *
     * @param projectDir root directory of the project
     * @return the populated ApiProject
     */
    public ApiProject scan(Path projectDir) {
        return scan(createScanPlan(projectDir, new ApiDocScanConfig()), null);
    }

    /**
     * Scan from explicit source roots (useful when you have already parsed project
     * info).
     */
    public ApiProject scan(ProjectInfo projectInfo) {
        return scan(createScanPlan(projectInfo, new ApiDocScanConfig()), null);
    }

    /**
     * Discovers Java files and applies the configured include and exclude rules.
     *
     * @param projectDir project root directory
     * @param config file discovery and concurrency settings
     * @return immutable plan that can be presented before parsing starts
     */
    public ApiDocScanPlan createScanPlan(Path projectDir, ApiDocScanConfig config) {
        ProjectInfo projectInfo = new ProjectParser().parse(projectDir);
        return createScanPlan(projectInfo, config);
    }

    /**
     * Builds a scan plan from already discovered project metadata.
     */
    public ApiDocScanPlan createScanPlan(ProjectInfo projectInfo, ApiDocScanConfig config) {
        ApiDocScanConfig effectiveConfig = config == null ? new ApiDocScanConfig() : config.copy();
        Path projectRoot = projectInfo.getProjectRoot();
        Set<Path> javaFiles = new LinkedHashSet<>();

        for (Path sourceRoot : projectInfo.getSourceRoots()) {
            if (sourceRoot == null || !Files.isDirectory(sourceRoot)) {
                continue;
            }
            try (Stream<Path> paths = Files.walk(sourceRoot)) {
                paths.filter(Files::isRegularFile)
                        .filter(file -> file.getFileName().toString().endsWith(".java"))
                        .map(file -> file.toAbsolutePath().normalize())
                        .forEach(javaFiles::add);
            } catch (IOException e) {
                log.warn("Failed to walk source root: {}", sourceRoot, e);
            }
        }

        List<Pattern> includes = compilePatterns(effectiveConfig.getIncludePatterns());
        List<Pattern> excludes = compilePatterns(effectiveConfig.getExcludePatterns());
        List<Path> effectiveFiles = javaFiles.stream()
                .filter(file -> matches(file, projectRoot, includes, excludes))
                .toList();
        return new ApiDocScanPlan(projectInfo, effectiveConfig, javaFiles.size(), effectiveFiles);
    }

    /**
     * Parses all files in a prepared plan and reports progress after each file.
     */
    public ApiProject scan(ApiDocScanPlan plan, ScanProgressListener progressListener) {
        ProjectInfo projectInfo = plan.getProjectInfo();
        ApiProject apiProject = new ApiProject();
        apiProject.setProjectName(projectInfo.getProjectName());
        apiProject.setVersion(projectInfo.getVersion());
        apiProject.setDescription(projectInfo.getDescription());
        apiProject.setBasePath(projectInfo.getContextPath());

        List<Path> files = plan.getEffectiveFiles();
        if (files.isEmpty()) {
            return apiProject;
        }

        List<List<ApiGroup>> parsedGroups = plan.getWorkerCount() > 1
                ? scanParallel(files, projectInfo, progressListener, plan.getWorkerCount())
                : scanSequential(files, projectInfo, progressListener);
        parsedGroups.stream().flatMap(List::stream).forEach(apiProject::addGroup);
        return apiProject;
    }

    private List<List<ApiGroup>> scanSequential(List<Path> files, ProjectInfo projectInfo,
            ScanProgressListener listener) {
        JavaParser javaParser = new JavaParser();
        TypeResolver typeResolver = new TypeResolver(projectInfo.getSourceRoots());
        List<List<ApiGroup>> result = new ArrayList<>();
        for (int i = 0; i < files.size(); i++) {
            checkCancelled();
            Path file = files.get(i);
            result.add(processJavaFile(file, javaParser, typeResolver, projectInfo.getProjectRoot()));
            notifyProgress(listener, i + 1, files.size(), file);
        }
        return result;
    }

    private List<List<ApiGroup>> scanParallel(List<Path> files, ProjectInfo projectInfo,
            ScanProgressListener listener, int workerCount) {
        ExecutorService executor = Executors.newFixedThreadPool(workerCount);
        AtomicInteger completed = new AtomicInteger();
        ThreadLocal<JavaParser> javaParsers = ThreadLocal.withInitial(JavaParser::new);
        ThreadLocal<TypeResolver> typeResolvers = ThreadLocal.withInitial(
                () -> new TypeResolver(projectInfo.getSourceRoots()));
        List<Future<List<ApiGroup>>> futures = new ArrayList<>();
        try {
            for (Path file : files) {
                futures.add(executor.submit(() -> {
                    checkCancelled();
                    try {
                        return processJavaFile(file, javaParsers.get(), typeResolvers.get(),
                                projectInfo.getProjectRoot());
                    } finally {
                        synchronized (completed) {
                            notifyProgress(listener, completed.incrementAndGet(), files.size(), file);
                        }
                    }
                }));
            }

            List<List<ApiGroup>> result = new ArrayList<>();
            for (Future<List<ApiGroup>> future : futures) {
                try {
                    result.add(future.get());
                } catch (InterruptedException e) {
                    futures.forEach(item -> item.cancel(true));
                    Thread.currentThread().interrupt();
                    throw new CancellationException("API parsing was cancelled");
                } catch (ExecutionException e) {
                    throw new IllegalStateException("Failed to parse API source", e.getCause());
                }
            }
            return result;
        } finally {
            executor.shutdownNow();
        }
    }

    private List<ApiGroup> processJavaFile(Path file, JavaParser javaParser, TypeResolver typeResolver,
            Path projectRoot) {
        try {
            ParseResult<CompilationUnit> result = javaParser.parse(file);
            if (!result.isSuccessful() || result.getResult().isEmpty()) {
                log.debug("Failed to parse: {}", file);
                return Collections.emptyList();
            }

            CompilationUnit cu = result.getResult().get();

            for (FrameworkApiParser parser : parsers) {
                if (parser.supports(cu)) {
                    List<ApiGroup> groups = parser.parse(cu, typeResolver);
                    String sourceFile = toDisplayPath(file, projectRoot);
                    groups.forEach(group -> group.setSourceFile(sourceFile));
                    return groups;
                }
            }
        } catch (IOException e) {
            log.warn("Cannot read file: {}", file, e);
        }
        return Collections.emptyList();
    }

    private static String toDisplayPath(Path file, Path projectRoot) {
        Path normalizedFile = file.toAbsolutePath().normalize();
        if (projectRoot != null) {
            Path normalizedRoot = projectRoot.toAbsolutePath().normalize();
            if (normalizedFile.startsWith(normalizedRoot)) {
                return normalizedRoot.relativize(normalizedFile).toString().replace('\\', '/');
            }
        }
        return normalizedFile.toString().replace('\\', '/');
    }

    private static List<Pattern> compilePatterns(List<String> globs) {
        if (globs == null) {
            return Collections.emptyList();
        }
        return globs.stream()
                .filter(pattern -> pattern != null && !pattern.isBlank())
                .map(String::trim)
                .map(WebApiScanner::globToRegex)
                .map(regex -> Pattern.compile(regex, Pattern.CASE_INSENSITIVE))
                .toList();
    }

    private static boolean matches(Path file, Path projectRoot, List<Pattern> includes, List<Pattern> excludes) {
        Path normalizedFile = file.toAbsolutePath().normalize();
        String relativePath;
        if (projectRoot != null) {
            Path normalizedRoot = projectRoot.toAbsolutePath().normalize();
            relativePath = normalizedFile.startsWith(normalizedRoot)
                    ? normalizedRoot.relativize(normalizedFile).toString()
                    : normalizedFile.toString();
        } else {
            relativePath = normalizedFile.toString();
        }
        String normalizedRelativePath = relativePath.replace('\\', '/');
        boolean included = includes.isEmpty()
                || includes.stream().anyMatch(pattern -> pattern.matcher(normalizedRelativePath).matches());
        return included
                && excludes.stream().noneMatch(pattern -> pattern.matcher(normalizedRelativePath).matches());
    }

    private static String globToRegex(String glob) {
        String normalized = glob.replace('\\', '/');
        StringBuilder regex = new StringBuilder("^");
        for (int i = 0; i < normalized.length(); i++) {
            char current = normalized.charAt(i);
            if (current == '*' && i + 1 < normalized.length() && normalized.charAt(i + 1) == '*') {
                i++;
                if (i + 1 < normalized.length() && normalized.charAt(i + 1) == '/') {
                    i++;
                    regex.append("(?:.*/)?");
                } else {
                    regex.append(".*");
                }
            } else if (current == '*') {
                regex.append("[^/]*");
            } else if (current == '?') {
                regex.append("[^/]");
            } else {
                if (".()[]{}+$^|".indexOf(current) >= 0) {
                    regex.append('\\');
                }
                regex.append(current);
            }
        }
        return regex.append('$').toString();
    }

    private static void notifyProgress(ScanProgressListener listener, int completed, int total, Path file) {
        if (listener != null) {
            listener.onFileParsed(completed, total, file);
        }
    }

    private static void checkCancelled() {
        if (Thread.currentThread().isInterrupted()) {
            throw new CancellationException("API parsing was cancelled");
        }
    }
}
