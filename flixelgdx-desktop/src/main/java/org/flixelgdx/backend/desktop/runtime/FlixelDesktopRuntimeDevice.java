/*
 * MIT License
 *
 * Copyright (c) 2026 stringdotjar
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package org.flixelgdx.backend.desktop.runtime;

import org.flixelgdx.FlixelGame;
import org.flixelgdx.backend.FlixelCrashHandler;
import org.flixelgdx.backend.FlixelGcTracker;
import org.flixelgdx.backend.FlixelHeapWatcher;
import org.flixelgdx.backend.FlixelLaunchArgs;
import org.flixelgdx.backend.FlixelMainThreadQueue;
import org.flixelgdx.backend.FlixelRuntimeDevice;
import org.flixelgdx.backend.FlixelRuntimeEnvironment;
import org.flixelgdx.backend.FlixelRuntimeKind;
import org.flixelgdx.backend.FlixelRuntimeMode;
import org.flixelgdx.backend.desktop.FlixelDesktopLauncher;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.signal.FlixelSignal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.lang.management.BufferPoolMXBean;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.RuntimeMXBean;
import java.net.URI;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.jar.JarFile;

/**
 * JVM desktop implementation of {@link FlixelRuntimeDevice}: heap sampling, classpath and JAR
 * checks, IDE detection, and default log directory resolution. Not used on TeaVM or other non-JVM
 * targets.
 */
public class FlixelDesktopRuntimeDevice implements FlixelRuntimeDevice {

  private final FlixelMainThreadQueue mainThreadQueue = new FlixelMainThreadQueue();
  private final FlixelGcTracker gcTracker = new FlixelGcTracker();
  private final FlixelHeapWatcher heapWatcher = new FlixelHeapWatcher();
  private final FlixelDesktopSingleInstance singleInstance = new FlixelDesktopSingleInstance();

  private FlixelRuntimeMode mode = FlixelRuntimeMode.RELEASE;
  private BufferPoolMXBean[] bufferPools;
  private FlixelLaunchArgs launchArgs = FlixelLaunchArgs.EMPTY;
  private GarbageCollectorMXBean[] collectors;
  private FlixelRuntimeEnvironment environment;
  private RuntimeMXBean runtimeBean;

  private boolean runtimeModeSet = false;
  private boolean runtimeBeanChecked;

  @Override
  public long getMaxJavaHeap() {
    long max = Runtime.getRuntime().maxMemory();
    return max == Long.MAX_VALUE ? 0L : max;
  }

  @Override
  public long getCommittedJavaHeap() {
    return Runtime.getRuntime().totalMemory();
  }

  /**
   * {@inheritDoc}
   *
   * <p>On the desktop this locks a file in the system's temporary folder and listens on a local socket beside it.
   * See {@link FlixelDesktopSingleInstance} for the details.
   */
  @Override
  public boolean requestSingleInstance(@NotNull String id) {
    return singleInstance.request(id, launchArgs);
  }

  @NotNull
  @Override
  public FlixelSignal<FlixelLaunchArgs> onSecondLaunch() {
    return singleInstance.getSignal();
  }

  /**
   * {@inheritDoc}
   *
   * <p>On the desktop this adds up every garbage collector the Java runtime reports (most runtimes run one for
   * young objects and one for old objects). The collectors are looked up once, so later calls do not allocate.
   */
  @Override
  public long getGcCount() {
    GarbageCollectorMXBean[] beans = loadCollectors();
    if (beans.length == 0) {
      return -1L;
    }
    long total = 0L;
    for (GarbageCollectorMXBean bean : beans) {
      long count = bean.getCollectionCount();
      if (count > 0L) {
        total += count;
      }
    }
    return total;
  }

  @Override
  public long getGcTimeMillis() {
    GarbageCollectorMXBean[] beans = loadCollectors();
    if (beans.length == 0) {
      return -1L;
    }
    long total = 0L;
    for (GarbageCollectorMXBean bean : beans) {
      long time = bean.getCollectionTime();
      if (time > 0L) {
        total += time;
      }
    }
    return total;
  }

  @Override
  public long getLastGcTimeMillis() {
    return gcTracker.getLastMillis();
  }

  @Override
  public long getJavaHeap() {
    Runtime runtime = Runtime.getRuntime();
    return runtime.totalMemory() - runtime.freeMemory();
  }

  /**
   * Returns the bytes of off-heap memory the JVM tracks for the game: direct buffers, memory-mapped files, and
   * native memory segments.
   *
   * <p>This is an estimate. Memory a native library allocates on its own (for example inside a GPU driver) is not
   * visible to the JVM, so it is not included. The buffer pools are looked up once on the first call, so later calls
   * do not allocate.
   *
   * @return Used off-heap memory in bytes, or {@code 0} when the JVM does not expose its buffer pools.
   */
  @Override
  public long getNativeHeap() {
    BufferPoolMXBean[] pools = bufferPools;
    if (pools == null) {
      pools = loadBufferPools();
      bufferPools = pools;
    }
    long total = 0L;
    for (BufferPoolMXBean pool : pools) {
      long used = pool.getMemoryUsed();
      if (used > 0L) {
        total += used;
      }
    }
    return total;
  }

  /**
   * {@inheritDoc}
   *
   * <p>On the desktop this is {@link FlixelRuntimeKind#NATIVE_IMAGE} inside a GraalVM native executable and
   * {@link FlixelRuntimeKind#JVM} otherwise.
   */
  @NotNull
  @Override
  public FlixelRuntimeKind getKind() {
    // GraalVM sets this property to "runtime" inside a native executable.
    return "runtime".equals(System.getProperty("org.graalvm.nativeimage.imagecode"))
        ? FlixelRuntimeKind.NATIVE_IMAGE
        : FlixelRuntimeKind.JVM;
  }

  @Nullable
  @Override
  public String getJavaVersion() {
    return System.getProperty("java.version");
  }

  @Nullable
  @Override
  public String getJavaVendor() {
    return System.getProperty("java.vendor");
  }

  /**
   * {@inheritDoc}
   *
   * <p>On the desktop this is when the Java runtime started, from its runtime bean. A runtime without
   * management support falls back to when the framework loaded.
   */
  @Override
  public long getStartTimeMillis() {
    RuntimeMXBean bean = loadRuntimeBean();
    return bean != null ? bean.getStartTime() : FlixelRuntimeDevice.super.getStartTimeMillis();
  }

  @Override
  public long getUptimeMillis() {
    RuntimeMXBean bean = loadRuntimeBean();
    return bean != null ? Math.max(0L, bean.getUptime()) : FlixelRuntimeDevice.super.getUptimeMillis();
  }

  /**
   * Describes how the game's code is being loaded on the desktop.
   *
   * <p>The checks run in this order, and the first match wins:
   *
   * <ol>
   *   <li>{@link FlixelRuntimeEnvironment#NATIVE_IMAGE} when the game is a GraalVM native executable.</li>
   *   <li>{@link FlixelRuntimeEnvironment#IDE} when the game was started from an IDE or from its class
   *       output folders.</li>
   *   <li>{@link FlixelRuntimeEnvironment#BUNDLED} when the game runs from a JAR on a Java runtime shipped
   *       with it: a {@code jre} folder next to the JAR (the {@code packagr} plugin's layout) or a {@code runtime}
   *       folder next to the JAR's folder (the {@code jpackage} layout).</li>
   *   <li>{@link FlixelRuntimeEnvironment#JAR} for any other runnable JAR.</li>
   *   <li>{@link FlixelRuntimeEnvironment#CLASSPATH} otherwise.</li>
   * </ol>
   *
   * <p>The result is worked out on the first call and remembered, so later calls are free.
   *
   * @return The current environment; never {@code null}.
   */
  @Override
  @NotNull
  public FlixelRuntimeEnvironment getEnvironment() {
    FlixelRuntimeEnvironment env = environment;
    if (env == null) {
      env = detectEnvironment();
      environment = env;
    }
    return env;
  }

  private FlixelRuntimeEnvironment detectEnvironment() {
    // GraalVM sets this property to "runtime" inside a native executable.
    if ("runtime".equals(System.getProperty("org.graalvm.nativeimage.imagecode"))) {
      return FlixelRuntimeEnvironment.NATIVE_IMAGE;
    }
    if (looksLikeIde()) {
      return FlixelRuntimeEnvironment.IDE;
    }
    if (!hasJarWithMainClass()) {
      return FlixelRuntimeEnvironment.CLASSPATH;
    }
    if (usesBundledRuntime(getWorkingDirectory(), System.getProperty("java.home"))) {
      return FlixelRuntimeEnvironment.BUNDLED;
    }
    return FlixelRuntimeEnvironment.JAR;
  }

  private static boolean usesBundledRuntime(@Nullable String jarPath, @Nullable String javaHome) {
    if (jarPath == null || javaHome == null) {
      return false;
    }
    try {
      Path jarDir = Path.of(jarPath).toAbsolutePath().normalize().getParent();
      if (jarDir == null) {
        return false;
      }
      Path home = Path.of(javaHome).toAbsolutePath().normalize();
      if (home.equals(jarDir.resolve("jre"))) {
        return true;
      }
      Path parent = jarDir.getParent();
      if (parent == null) {
        return false;
      }
      // On macOS, the Java packaging tool nests the runtime's home inside a bundle at runtime/Contents/Home.
      Path runtime = parent.resolve("runtime");
      return home.equals(runtime) || home.equals(runtime.resolve("Contents").resolve("Home"));
    } catch (InvalidPathException e) {
      return false;
    }
  }

  @Override
  @Nullable
  public String getWorkingDirectory() {
    try {
      URI uri = FlixelDesktopRuntimeDevice.class.getProtectionDomain()
          .getCodeSource()
          .getLocation()
          .toURI();
      Path normalized = Paths.get(uri).toAbsolutePath().normalize();
      return normalized.toString().replace('\\', '/');
    } catch (Exception e) {
      return null;
    }
  }

  @Override
  @NotNull
  public String getDefaultLogsFolderPath() {
    String path = getWorkingDirectory();
    if (path == null) {
      path = "";
    }
    path = path.replaceAll("/$", "");
    if (isRunningInIDE()) {
      String userDirRaw = System.getProperty("user.dir", "");
      String projectRoot = inferIdeProjectRootDirectory();
      if (!ideLogsRootCompatibleWithUserDir(projectRoot, userDirRaw)) {
        projectRoot = null;
      }
      if (projectRoot == null || projectRoot.isEmpty()) {
        projectRoot = stripIdeOutputSegments(path);
      }
      if (!ideLogsRootCompatibleWithUserDir(projectRoot, userDirRaw)) {
        projectRoot = null;
      }
      if (projectRoot == null || projectRoot.isEmpty()) {
        projectRoot = userDirRaw;
      }
      projectRoot = projectRoot.replaceAll("/$", "");
      if (projectRoot.endsWith("/assets")) {
        projectRoot = projectRoot.substring(0, projectRoot.length() - "/assets".length());
      }
      return projectRoot.replaceAll("/$", "") + "/logs";
    }
    if (isRunningFromJar()) {
      int lastSlash = path.lastIndexOf('/');
      if (lastSlash > 0) {
        path = path.substring(0, lastSlash);
      }
      return path.replaceAll("/$", "") + "/logs";
    }
    String cwd = System.getProperty("user.dir", "");
    String base = (cwd.isEmpty() ? path : cwd).replaceAll("/$", "");
    if (base.endsWith("/assets")) {
      base = base.substring(0, base.length() - "/assets".length());
    }
    return base + "/logs";
  }

  @Override
  public @NotNull FlixelRuntimeMode getMode() {
    return mode;
  }

  @Override
  public void setMode(@NotNull FlixelRuntimeMode mode) {
    Objects.requireNonNull(mode, "The provided runtime mode cannot be null.");
    if (!runtimeModeSet) {
      this.mode = mode;
      runtimeModeSet = true;
    } else {
      throw new RuntimeException("The runtime mode has already been set, it cannot be changed.");
    }
  }

  @Override
  public void setCrashHandler(@NotNull FlixelCrashHandler handler) {
    Thread.setDefaultUncaughtExceptionHandler(handler::onCrash);
  }

  @Override
  public void queueMainThread(@NotNull Runnable action) {
    mainThreadQueue.add(action);
  }

  @Override
  public void runMainThreadTasks() {
    mainThreadQueue.run();
    gcTracker.update(getGcCount(), getGcTimeMillis());
    // This runs once per frame on the main thread, so it is also where the heap watcher gets its numbers.
    Runtime runtime = Runtime.getRuntime();
    heapWatcher.update(System.nanoTime(), runtime.totalMemory() - runtime.freeMemory(), runtime.maxMemory());
  }

  @NotNull
  @Override
  public FlixelSignal<Void> onHeapNearlyFull() {
    return heapWatcher.getSignal();
  }

  @Override
  public int getHeapWarningThreshold() {
    return heapWatcher.getThreshold();
  }

  @Override
  public void setHeapWarningThreshold(int percent) {
    heapWatcher.setThreshold(percent);
  }

  private static BufferPoolMXBean[] loadBufferPools() {
    try {
      return ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).toArray(new BufferPoolMXBean[0]);
    } catch (RuntimeException | LinkageError e) {
      // Some runtimes (such as a native image without management support) do not expose the pools.
      return new BufferPoolMXBean[0];
    }
  }

  private GarbageCollectorMXBean[] loadCollectors() {
    GarbageCollectorMXBean[] beans = collectors;
    if (beans == null) {
      try {
        beans = ManagementFactory.getGarbageCollectorMXBeans().toArray(new GarbageCollectorMXBean[0]);
      } catch (RuntimeException | LinkageError e) {
        // Some runtimes (such as a native image without management support) do not expose the collectors.
        beans = new GarbageCollectorMXBean[0];
      }
      collectors = beans;
    }
    return beans;
  }

  @Nullable
  private RuntimeMXBean loadRuntimeBean() {
    if (!runtimeBeanChecked) {
      runtimeBeanChecked = true;
      try {
        runtimeBean = ManagementFactory.getRuntimeMXBean();
      } catch (RuntimeException | LinkageError e) {
        // Some runtimes (such as a native image without management support) do not expose the runtime bean.
        runtimeBean = null;
      }
    }
    return runtimeBean;
  }

  /**
   * {@code true} when {@code candidate} is plausibly the IDE project directory for log files relative to
   * {@code user.dir}. Rejects unrelated folders (for example a lone framework module on the classpath while the game
   * runs from another directory).
   */
  private static boolean ideLogsRootCompatibleWithUserDir(@Nullable String candidate, String userDir) {
    if (candidate == null || candidate.isEmpty()) {
      return false;
    }
    if (userDir == null || userDir.isEmpty()) {
      return !isTrivialFilesystemRoot(candidate);
    }
    String c = normalizePathForCompare(candidate);
    String u = normalizePathForCompare(userDir);
    if (isTrivialFilesystemRoot(c)) {
      return false;
    }
    return pathAncestorMatches(c, u) || pathAncestorMatches(u, c);
  }

  private boolean hasJarWithMainClass() {
    try {
      String path = getWorkingDirectory();
      if (path == null) {
        return false;
      }
      if (!path.endsWith(".jar")) {
        return false;
      }
      try (JarFile jar = new JarFile(path)) {
        var manifest = jar.getManifest();
        return manifest != null && manifest.getMainAttributes().getValue("Main-Class") != null;
      }
    } catch (Exception e) {
      return false;
    }
  }

  private boolean looksLikeIde() {
    if (System.getProperty("idea.launcher.port") != null) {
      return true;
    }
    if (System.getProperty("idea.paths.selector") != null) {
      return true;
    }
    if (System.getProperty("java.class.path", "").contains("idea_rt.jar")) {
      return true;
    }
    if (System.getProperty("eclipse.application") != null) {
      return true;
    }
    if (classpathContainsIdeStyleOutput()) {
      return true;
    }
    String path = getWorkingDirectory();
    if (path == null) {
      return false;
    }
    if (path.contains("out/production")) {
      return true;
    }
    if (path.contains("bin/")) {
      return true;
    }
    if (path.contains("build/classes")) {
      return true;
    }
    return path.contains("build/libs") && path.endsWith(".jar") && !hasJarWithMainClass();
  }

  private static boolean classpathContainsIdeStyleOutput() {
    String cp = System.getProperty("java.class.path", "");
    if (cp.isEmpty()) {
      return false;
    }
    String normalized = cp.replace('\\', '/');
    return normalized.contains("build/classes")
        || normalized.contains("out/production")
        || normalized.contains("/bin/");
  }

  @Nullable
  private static String moduleRootFromClasspathEntry(@Nullable String entry) {
    if (entry == null || entry.isEmpty()) {
      return null;
    }
    if (entry.charAt(0) == '"' && entry.length() >= 2 && entry.charAt(entry.length() - 1) == '"') {
      entry = entry.substring(1, entry.length() - 1);
    }
    String forward = entry.replace('\\', '/');
    int idx = forward.indexOf("build/classes");
    if (idx >= 0) {
      return trimTrailingPathSeparators(entry.substring(0, idx));
    }
    idx = forward.indexOf("out/production");
    if (idx >= 0) {
      return trimTrailingPathSeparators(entry.substring(0, idx));
    }
    idx = forward.indexOf("/bin/");
    if (idx >= 0) {
      return trimTrailingPathSeparators(entry.substring(0, idx));
    }
    return null;
  }

  private static String trimTrailingPathSeparators(String path) {
    int end = path.length();
    while (end > 0) {
      char c = path.charAt(end - 1);
      if (c == '/' || c == '\\') {
        end--;
      } else {
        break;
      }
    }
    return end == path.length() ? path : path.substring(0, end);
  }

  @Nullable
  private static String inferIdeProjectRootDirectory() {
    FlixelArray<String> roots = collectNormalizedModuleRootsFromClasspath();
    if (roots.isEmpty()) {
      return null;
    }
    String common = longestCommonDirectoryPrefix(roots);
    if (common != null && !common.isEmpty() && !isTrivialFilesystemRoot(common)) {
      return common;
    }
    String userDir = System.getProperty("user.dir", "");
    String mostRootsUnderWalk = deepestUserDirAncestorCoveringMostModuleRoots(userDir, roots);
    if (mostRootsUnderWalk != null && !mostRootsUnderWalk.isEmpty() && !isTrivialFilesystemRoot(mostRootsUnderWalk)) {
      return mostRootsUnderWalk;
    }
    String matched = longestModuleRootMatchingUserDir(roots, userDir);
    return matched;
  }

  /**
   * Walks {@code user.dir} upward and selects the deepest directory that matches the greatest number
   * of IDE classpath module roots as descendants. Stabilizes Gradle sibling layouts ({@code core},
   * {@code desktop}) whose roots share neither prefix nor a usable shallow common directory prefix with a
   * stray composite-build framework checkout or Gradle caches entry on the classpath.
   *
   * @param userDir Current {@code user.dir}.
   * @param roots Normalized module root directories derived from classpath entries (never {@code null}).
   * @return The suggested multi-module project directory, or {@code null} if no ancestor matched any root.
   */
  @Nullable
  private static String deepestUserDirAncestorCoveringMostModuleRoots(String userDir, FlixelArray<String> roots) {
    if (userDir == null || userDir.isEmpty()) {
      return null;
    }
    String cursor = normalizePathForCompare(userDir);
    if (cursor.isEmpty()) {
      return null;
    }

    String best = null;
    int bestCount = -1;

    for (int guard = 0; guard < 64 && cursor != null && !cursor.isEmpty(); guard++) {
      if (isTrivialFilesystemRoot(cursor)) {
        break;
      }
      int count = countRootsUnderAncestor(cursor, roots);
      if (count > bestCount) {
        bestCount = count;
        best = cursor;
      } else if (count == bestCount && count > 0 && best != null && cursor.length() > best.length()) {
        best = cursor;
      }
      cursor = parentDirectory(cursor);
    }
    return bestCount > 0 ? best : null;
  }

  private static int countRootsUnderAncestor(String ancestor, FlixelArray<String> roots) {
    int count = 0;
    for (int i = 0, n = roots.getSize(); i < n; i++) {
      if (pathAncestorMatches(ancestor, roots.get(i))) {
        count++;
      }
    }
    return count;
  }

  /**
   * {@code true} when {@code path} equals {@code ancestor} or is contained under it ({@code ancestor/sub/...}).
   */
  private static boolean pathAncestorMatches(String ancestor, String path) {
    if (ancestor.isEmpty()) {
      return false;
    }
    String a = normalizePathForCompare(ancestor);
    String p = normalizePathForCompare(path);
    if (p.equals(a)) {
      return true;
    }
    return p.startsWith(a + "/");
  }

  /**
   * Parent directory of a normalized POSIX-ish path, or {@code null} when absent or already at root.
   */
  @Nullable
  private static String parentDirectory(String path) {
    if (path == null || path.isEmpty()) {
      return null;
    }
    String p = normalizePathForCompare(path);
    if (p.isEmpty()) {
      return null;
    }
    if ("/".equals(p)) {
      return null;
    }
    int slash = p.lastIndexOf('/');
    if (slash < 0) {
      return null;
    }
    if (slash == 0) {
      return "/";
    }
    return p.substring(0, slash);
  }

  /**
   * {@code true} for filesystem roots such as {@code /} or a lone Windows drive letter segment where resolving logs would be meaningless.
   */
  private static boolean isTrivialFilesystemRoot(@Nullable String path) {
    if (path == null || path.isEmpty()) {
      return true;
    }
    String p = normalizePathForCompare(path);
    return "/".equals(p) || (p.length() == 2 && p.charAt(1) == ':');
  }

  private static char classpathSeparatorChar() {
    String ps = File.pathSeparator;
    if (ps != null && !ps.isEmpty()) {
      return ps.charAt(0);
    }
    return ':';
  }

  private static FlixelArray<String> collectNormalizedModuleRootsFromClasspath() {
    FlixelArray<String> roots = new FlixelArray<>(8);
    String cp = System.getProperty("java.class.path", "");
    char sep = classpathSeparatorChar();
    int start = 0;
    while (start <= cp.length()) {
      int next = cp.indexOf(sep, start);
      String entry = next < 0 ? cp.substring(start) : cp.substring(start, next);
      start = next + 1;
      String moduleRoot = moduleRootFromClasspathEntry(entry);
      if (moduleRoot != null) {
        String normalized = normalizePathForCompare(moduleRoot);
        if (!normalized.isEmpty() && !roots.contains(normalized, false)) {
          roots.add(normalized);
        }
      }
      if (next < 0) {
        break;
      }
    }
    return roots;
  }

  private static String normalizePathForCompare(String path) {
    return trimTrailingPathSeparators(path.replace('\\', '/'));
  }

  @Nullable
  private static String longestModuleRootMatchingUserDir(FlixelArray<String> roots, String userDir) {
    if (userDir == null || userDir.isEmpty()) {
      return null;
    }
    String ud = normalizePathForCompare(userDir);
    String best = null;
    int bestLen = -1;
    for (int i = 0, n = roots.getSize(); i < n; i++) {
      String r = roots.get(i);
      if (pathPrefixMatches(ud, r) && r.length() > bestLen) {
        bestLen = r.length();
        best = r;
      }
    }
    return best;
  }

  private static boolean pathPrefixMatches(String path, String prefix) {
    if (!path.startsWith(prefix)) {
      return false;
    }
    return path.length() == prefix.length() || path.charAt(prefix.length()) == '/';
  }

  @Nullable
  private static String longestCommonDirectoryPrefix(FlixelArray<String> paths) {
    String first = paths.get(0);
    int end = first.length();
    for (int i = 1, n = paths.getSize(); i < n; i++) {
      end = sharedPrefixLength(first, paths.get(i), end);
      if (end == 0) {
        return null;
      }
    }
    return directoryPrefix(first, end);
  }

  private static int sharedPrefixLength(String a, String b, int maxLen) {
    int n = Math.min(Math.min(a.length(), b.length()), maxLen);
    int i = 0;
    for (; i < n; i++) {
      char ca = normalizeSlashForCompare(a.charAt(i));
      char cb = normalizeSlashForCompare(b.charAt(i));
      if (ca != cb) {
        break;
      }
    }
    return i;
  }

  private static char normalizeSlashForCompare(char c) {
    return c == '\\' ? '/' : c;
  }

  @Nullable
  private static String directoryPrefix(String path, int endExclusive) {
    if (endExclusive <= 0) {
      return null;
    }
    int e = endExclusive;
    while (e > 0 && path.charAt(e - 1) != '/' && path.charAt(e - 1) != '\\') {
      e--;
    }
    while (e > 0 && (path.charAt(e - 1) == '/' || path.charAt(e - 1) == '\\')) {
      e--;
    }
    return e > 0 ? path.substring(0, e) : null;
  }

  private static String stripIdeOutputSegments(String path) {
    if (path.isEmpty()) {
      return "";
    }
    String forward = path.replace('\\', '/');
    int idx = forward.indexOf("build/classes");
    if (idx >= 0) {
      return trimTrailingPathSeparators(path.substring(0, idx));
    }
    idx = forward.indexOf("out/production");
    if (idx >= 0) {
      return trimTrailingPathSeparators(path.substring(0, idx));
    }
    idx = forward.indexOf("/bin/");
    if (idx >= 0) {
      return trimTrailingPathSeparators(path.substring(0, idx));
    }
    return "";
  }

  @NotNull
  @Override
  public FlixelLaunchArgs getLaunchArgs() {
    return launchArgs;
  }

  /**
   * Sets the launch arguments this device reports. {@link FlixelDesktopLauncher} calls this with the arguments
   * given to {@link FlixelDesktopLauncher#launch(String[], FlixelGame)} or one of its other {@code launch(...)}
   * methods that take them.
   *
   * @param launchArgs The launch arguments.
   * @throws NullPointerException If {@code launchArgs} is {@code null}.
   */
  public void setLaunchArgs(@NotNull FlixelLaunchArgs launchArgs) {
    this.launchArgs = Objects.requireNonNull(launchArgs, "The launch arguments cannot be null.");
  }
}
