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
package org.flixelgdx.backend.html5;

import org.flixelgdx.Flixel;
import org.flixelgdx.logging.FlixelExceptionUtil;
import org.flixelgdx.runtime.FlixelCrashHandler;
import org.flixelgdx.runtime.FlixelLaunchArgs;
import org.flixelgdx.runtime.FlixelMainThreadQueue;
import org.flixelgdx.runtime.FlixelRuntimeDevice;
import org.flixelgdx.runtime.FlixelRuntimeEnvironment;
import org.flixelgdx.runtime.FlixelRuntimeKind;
import org.flixelgdx.runtime.FlixelRuntimeMode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.teavm.classlib.PlatformDetector;
import org.teavm.jso.JSBody;

import java.util.Objects;

/**
 * Reports what a browser can tell a game about the machine it runs on, which is very little.
 *
 * <p>A desktop runtime device can inspect the JVM's memory, the working directory, and whether it
 * was launched from a JAR. A sandboxed browser tab exposes none of that. The one useful signal some
 * browsers offer is a rough JavaScript heap size through {@code performance.memory}, which this
 * class surfaces for the debug overlay; everything else returns the safe default the interface
 * already provides.
 *
 * <p>On web, {@link #setCrashHandler} wires crash detection into two browser-level error signals:
 * {@code window.onerror}, which fires for uncaught JavaScript exceptions and WebAssembly traps that
 * escape the Java exception system, and {@code window.unhandledrejection}, which fires for unhandled
 * Promise rejections. Both are installed as pure JavaScript handlers (no {@code @JSFunctor} callback)
 * so they work on both the JavaScript and WebAssembly GC TeaVM targets. They log to
 * {@code console.error}, show the crash overlay, and persist the report to {@code localStorage}.
 * Java exceptions thrown inside the game loop are handled separately by the try-catch in
 * {@link FlixelHtml5Runner}, which routes them through the stored {@link FlixelCrashHandler}.
 */
public class FlixelHtml5RuntimeDevice implements FlixelRuntimeDevice {

  private final FlixelMainThreadQueue mainThreadQueue = new FlixelMainThreadQueue();

  private FlixelRuntimeMode mode = FlixelRuntimeMode.RELEASE;
  private FlixelLaunchArgs launchArgs = FlixelLaunchArgs.EMPTY;
  private FlixelCrashHandler crashHandler;

  private boolean runtimeModeSet = false;

  @Override
  public long getJavaHeap() {
    return usedHeapBytes();
  }

  /**
   * {@inheritDoc}
   *
   * <p>On the web this is {@link FlixelRuntimeKind#TEAVM_WASM} for a WebAssembly build and
   * {@link FlixelRuntimeKind#TEAVM_JS} for a JavaScript build. TeaVM answers the question while it compiles the
   * game, so the check costs nothing at runtime.
   */
  @NotNull
  @Override
  public FlixelRuntimeKind getKind() {
    return PlatformDetector.isWebAssemblyGC() ? FlixelRuntimeKind.TEAVM_WASM : FlixelRuntimeKind.TEAVM_JS;
  }

  @Override
  @NotNull
  public FlixelRuntimeEnvironment getEnvironment() {
    return FlixelRuntimeEnvironment.BROWSER;
  }

  /**
   * {@inheritDoc}
   *
   * <p>On the web this is when the page started loading, from {@code performance.timeOrigin}.
   */
  @Override
  public long getStartTimeMillis() {
    return (long) timeOrigin();
  }

  @Override
  public long getUptimeMillis() {
    return Math.max(0L, (long) performanceNow());
  }

  @Override
  public int getUtcOffsetMillis(long epochMillis) {
    return (int) utcOffset((double) epochMillis);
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

  /**
   * Stores the crash handler for use by the game loop and installs two pure-JavaScript browser
   * error listeners.
   *
   * <p>{@code window.onerror} handles uncaught JavaScript exceptions and WebAssembly traps.
   * {@code window.unhandledrejection} handles bare Promise rejections. Both are installed as
   * self-contained JavaScript functions with no callback into Java via
   * {@code window.__flixelShowCrash}, which also handles crash persistence and the Copy report
   * overlay.
   *
   * <p>The handler is wrapped so that Java-side crashes also go through
   * {@code window.__flixelShowCrash} before the platform-agnostic handler runs. Calling it first
   * ensures the crash overlay (with its Copy report button) is in place before
   * {@code alert.error()} is called inside the handler; the duplicate-overlay guard in
   * {@link FlixelHtml5Alerter} then skips creating a second one.
   *
   * <p>A {@code @JSFunctor} callback is intentionally not used here. Pure JavaScript handlers keep
   * the crash path self-contained and free of any Java callback, which is the most robust option for
   * code that must run even when the Java side is already unwinding from a fatal error. This also
   * sidesteps a hard limitation of the TeaVM version the framework targets (0.13.0): its WebAssembly
   * GC code generator cannot emit a valid function for a {@code @JSFunctor} whose method returns a
   * non-void type or takes a {@code JSObject} parameter. It generates a nameless function statement
   * instead of a function expression, which throws a {@code SyntaxError} at module load time. Any
   * callback that does cross a {@code @JSFunctor} boundary on this backend must therefore return
   * {@code void} and accept only primitives or strings, with any {@code JSObject} unpacked inside the
   * JavaScript wrapper before the call back into Java.
   *
   * @param handler The crash handler to install.
   */
  @Override
  public void setCrashHandler(@NotNull FlixelCrashHandler handler) {
    Objects.requireNonNull(handler, "handler cannot be null");
    this.crashHandler = (thread, throwable) -> {
      String threadName = thread != null ? thread.getName() : "main";
      String msg = "There was an uncaught exception on thread \"" + threadName + "\"!\n"
          + FlixelExceptionUtil.getFullExceptionMessage(throwable);
      // A game that failed to start may have its own message for the player. The handler below reports
      // the same exception again and gets the same answer.
      if (!Flixel.boot.fail(throwable)) {
        // Show the crash overlay (Copy report) and persist before delegating. alert.error() inside
        // the handler skips creating a second overlay because the id is already present.
        showJavaCrashOverlay("Uncaught Exception", msg);
      }
      handler.onCrash(thread, throwable);
    };
    installJsErrorHandlers();
  }

  @Override
  public void queueMainThread(@NotNull Runnable action) {
    mainThreadQueue.add(action);
  }

  @Override
  public void runMainThreadTasks() {
    mainThreadQueue.run();
  }

  @JSBody(script = "return performance.timeOrigin || (Date.now() - performance.now());")
  private static native double timeOrigin();

  @JSBody(script = "return performance.now();")
  private static native double performanceNow();

  @NotNull
  @Override
  public FlixelLaunchArgs getLaunchArgs() {
    return launchArgs;
  }

  /**
   * Sets the launch arguments this device reports. {@link FlixelHtml5Launcher} calls this with the page's URL
   * query parameters.
   *
   * @param launchArgs The launch arguments.
   * @throws NullPointerException If {@code launchArgs} is {@code null}.
   */
  public void setLaunchArgs(@NotNull FlixelLaunchArgs launchArgs) {
    this.launchArgs = Objects.requireNonNull(launchArgs, "The launch arguments cannot be null.");
  }

  /**
   * Returns the crash handler installed by {@link #setCrashHandler}.
   *
   * @return The installed crash handler, or {@code null} if none has been set.
   */
  @Nullable
  public FlixelCrashHandler getCrashHandler() {
    return crashHandler;
  }

  /**
   * Defines the two shared overlay globals and installs the browser error listeners.
   *
   * <p>{@code window.__flixelOverlay(title, message, titleColor, isCrash)} is the single
   * overlay-building function used by both alert dialogs and crash reports. When {@code isCrash}
   * is {@code false} it sets {@code window.__flixelAlertPaused} and shows an OK button that
   * resumes the game loop. When {@code isCrash} is {@code true} it shows a Copy report button
   * that writes a structured crash report to the clipboard.
   *
   * <p>{@code window.__flixelShowCrash(title, message)} wraps {@code __flixelOverlay} with the
   * extra steps specific to crashes: logging to {@code console.error} and persisting the report
   * to {@code localStorage}. It is called by both browser error listeners and
   * {@link #showJavaCrashOverlay}.
   *
   * <p>{@code window.onerror} and {@code window.unhandledrejection} are installed here as
   * self-contained JavaScript handlers with no callback into Java, so they keep working even while
   * the Java side is unwinding from a fatal error.
   */
  @JSBody(script = """
      window.__flixelOverlay = function(title, message, titleColor, isCrash) {
        if (!document.body || document.getElementById('flixel-crash-overlay')) { return; }
        var overlay = document.createElement('div');
        overlay.id = 'flixel-crash-overlay';
        overlay.style.cssText = 'position:fixed;inset:0;z-index:99999;background:rgba(0,0,0,0.85);'
          + 'display:flex;align-items:center;justify-content:center;'
          + 'font-family:monospace;padding:16px;box-sizing:border-box;';
        var box = document.createElement('div');
        box.style.cssText = 'background:#111;border:1px solid #333;'
          + 'padding:20px 24px;width:max-content;max-width:80vw;max-height:80vh;overflow-y:auto;'
          + 'color:#ccc;box-sizing:border-box;';
        var titleEl = document.createElement('p');
        titleEl.style.cssText = 'margin:0 0 12px 0;font-size:0.9em;color:' + titleColor + ';';
        titleEl.textContent = title;
        var msgEl = document.createElement('p');
        msgEl.style.cssText = 'margin:0 0 16px 0;font-size:0.82em;line-height:1.5;'
          + 'white-space:pre-wrap;word-break:break-word;';
        msgEl.textContent = message;
        var btn = document.createElement('button');
        btn.style.cssText = 'background:#222;color:#ccc;border:1px solid #444;'
          + 'padding:5px 12px;cursor:pointer;font-family:monospace;font-size:0.8em;';
        if (isCrash) {
          btn.textContent = 'Copy report';
          var report = (document.title || 'Game') + ' Crash Report\\n'
            + new Date().toISOString() + '\\n'
            + 'Browser: ' + navigator.userAgent + '\\n'
            + 'URL: ' + window.location.href + '\\n\\n'
            + title + '\\n' + message;
          btn.onclick = function () {
            if (navigator.clipboard) { navigator.clipboard.writeText(report).catch(function () {}); }
            btn.textContent = 'Copied';
            setTimeout(function () { btn.textContent = 'Copy report'; }, 2000);
          };
        } else {
          window.__flixelAlertPaused = true;
          btn.textContent = 'OK';
          btn.onclick = function () {
            window.__flixelAlertPaused = false;
            if (overlay.parentNode) { overlay.parentNode.removeChild(overlay); }
          };
        }
        box.appendChild(titleEl);
        box.appendChild(msgEl);
        box.appendChild(btn);
        overlay.appendChild(box);
        document.body.appendChild(overlay);
      };
      window.__flixelShowCrash = function(title, message) {
        console.error('[FlixelGDX] ' + title + ': ' + message);
        try {
          localStorage.setItem('flixelgdx_last_crash', JSON.stringify({
            time: new Date().toISOString(),
            title: title,
            message: message,
            ua: navigator.userAgent,
            url: window.location.href
          }));
        } catch (e) {}
        window.__flixelOverlay(title, message, '#e94560', true);
      };
      window.onerror = function(msg, src, line, col, err) {
        var detail = err ? (err.stack || err.message || msg) : (msg || 'Unknown JavaScript error');
        detail += '\\n[' + (src || '?') + ':' + (line || '?') + ']';
        window.__flixelShowCrash('JavaScript Error', detail);
        return true;
      };
      window.addEventListener('unhandledrejection', function(event) {
        var r = event.reason;
        var reason = r ? (r.stack || r.message || String(r)) : 'Unknown rejection reason';
        window.__flixelShowCrash('Promise Rejection', reason);
      });
      """)
  private static native void installJsErrorHandlers();

  @JSBody(params = { "title", "message" }, script = """
      if (typeof window.__flixelShowCrash === 'function') {
        window.__flixelShowCrash(title, message);
      }
      """)
  private static native void showJavaCrashOverlay(String title, String message);

  @JSBody(script = """
      return (window.performance && window.performance.memory)
        ? window.performance.memory.usedJSHeapSize : 0;
      """)
  private static native double usedHeap();

  /**
   * Asks the browser how far its local time zone is from UTC at the given moment.
   *
   * <p>JavaScript reports the difference in minutes with the opposite sign (UTC-5 is {@code 300}), so
   * the script flips the sign and converts to milliseconds. The moment is a {@code double} because a
   * Java {@code long} is not a plain JavaScript number.
   *
   * @param epochMillis The moment to look up, in milliseconds since the Unix epoch.
   * @return The local offset from UTC in milliseconds, positive east of UTC.
   */
  @JSBody(params = { "epochMillis" }, script = """
      return -new Date(epochMillis).getTimezoneOffset() * 60000;
      """)
  private static native double utcOffset(double epochMillis);

  /**
   * Reads the used JavaScript heap in bytes, or zero on browsers that do not expose it.
   *
   * <p>The value is read as a {@code double} because the browser reports it as a plain JavaScript
   * number, then narrowed to the {@code long} the interface expects.
   *
   * @return The used heap in bytes.
   */
  private static long usedHeapBytes() {
    return (long) usedHeap();
  }
}
