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
package org.flixelgdx.backend.desktop.graal;

import org.flixelgdx.backend.desktop.audio.FlixelMiniAudioFfm;
import org.graalvm.nativeimage.hosted.Feature;
import org.graalvm.nativeimage.hosted.RuntimeForeignAccess;
import org.graalvm.nativeimage.hosted.RuntimeResourceAccess;

import java.lang.foreign.FunctionDescriptor;

/**
 * GraalVM {@link Feature} that prepares the desktop backend for native-image compilation.
 *
 * <p>GraalVM's closed-world assumption strips out classes, methods, and resources that are not
 * reachable through static analysis. This feature explicitly registers two things that the
 * static analyzer cannot see on its own:
 *
 * <ul>
 *   <li><b>Foreign calls</b>: {@link FlixelMiniAudioFfm} calls the miniaudio library through Java's
 *       foreign function API, and GraalVM only allows foreign calls whose shapes were registered at
 *       build time. Every shape it uses is registered here.</li>
 *   <li><b>Bundled platform natives</b>: the miniaudio shared libraries
 *       ({@code libflixel_miniaudio.so}, {@code flixel_miniaudio.dll},
 *       {@code libflixel_miniaudio.dylib}) are embedded as classpath resources and extracted to a
 *       temp file at run time by {@link FlixelMiniAudioFfm}. GraalVM excludes
 *       resources unless they are explicitly declared; each platform variant is registered
 *       individually so the correct binary ships inside the native image.</li>
 * </ul>
 *
 * <p>LWJGL (SDL3, stb) ships its own native-image support inside each module JAR, so
 * those libraries do not need to be handled here.
 *
 * <p>The WebGPU library is called through Java's foreign function API too. jwebgpu generates the
 * metadata for its calls itself and ships it inside its jars: every foreign call and callback, the
 * native access flag, and the native library of each platform as a resource. Nothing about WebGPU
 * needs to be registered here. Native images need GraalVM for JDK 25 or newer, on a platform GraalVM
 * supports foreign calls on (Linux x86_64 and AArch64, Windows x86_64, and macOS AArch64).
 *
 * <p>This feature is wired in automatically by the {@code META-INF/native-image} properties file
 * bundled with the desktop module JAR; game projects do not need to reference it directly.
 */
public class FlixelGraalFeature implements Feature {

  @Override
  public void beforeAnalysis(BeforeAnalysisAccess access) {
    // Register every function shape the miniaudio binding calls, so its downcalls are allowed in
    // the native image.
    for (FunctionDescriptor descriptor : FlixelMiniAudioFfm.getDescriptors()) {
      RuntimeForeignAccess.registerForDowncall(descriptor);
    }

    // Include the bundled platform natives so FlixelMiniAudioFfm can extract and load them from a
    // temp file at run time.
    Module module = FlixelGraalFeature.class.getModule();
    RuntimeResourceAccess.addResource(module, "org/flixelgdx/natives/libflixel_miniaudio.so");
    RuntimeResourceAccess.addResource(module, "org/flixelgdx/natives/flixel_miniaudio.dll");
    RuntimeResourceAccess.addResource(module, "org/flixelgdx/natives/libflixel_miniaudio.dylib");
  }
}
