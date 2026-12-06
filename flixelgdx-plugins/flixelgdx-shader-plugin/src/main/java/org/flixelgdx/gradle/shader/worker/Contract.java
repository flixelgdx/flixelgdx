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
package org.flixelgdx.gradle.shader.worker;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One named preamble as the plugin sees it: its WGSL text and the numbers that describe its pipeline.
 *
 * <p>A preamble is a pair of files in the folder {@value #FOLDER} of a jar or resource folder:
 * {@code <name>.wgsl} holds the WGSL text that is put in front of a shader, and {@code <name>.properties} holds
 * the contract the validator needs to build the same pipeline the renderer builds:
 *
 * <pre>{@code
 * entry.fragment=fs_main
 * entry.vertex=vs_main
 * entry.defaultVertex=flixel_vs
 * framework.group=0
 * framework.binding.0=uniform 80 vertex fragment
 * framework.binding.1=texture_2d fragment
 * framework.binding.2=sampler fragment
 * shader.group=1
 * shader.binding=0
 * vertex.attributes=position:float32x2,uv:float32x2,color:unorm8x4
 * vertex.stride=20
 * }</pre>
 *
 * <ul>
 *   <li>{@code entry.fragment} is the fragment entry point every shader must define, {@code entry.vertex} the
 *       optional custom vertex entry point, and {@code entry.defaultVertex} the preamble's own vertex entry point,
 *       used when a shader has no custom one.</li>
 *   <li>{@code framework.group} is the bind group the preamble declares, and each {@code framework.binding.<n>}
 *       describes binding {@code n} of it as {@code <kind> [min size] [stages]}. The kind is one of
 *       {@code uniform}, {@code storage}, {@code read_only_storage}, {@code texture_2d}, {@code texture_2d_array},
 *       {@code texture_cube}, {@code texture_3d}, {@code texture_depth_2d}, {@code sampler},
 *       {@code sampler_non_filtering} and {@code sampler_comparison}. The optional number is the smallest buffer
 *       size in bytes, and the stages are {@code vertex} and/or {@code fragment} (both when none is given).</li>
 *   <li>{@code shader.group} and {@code shader.binding} say where a shader's own uniform struct lives.</li>
 *   <li>{@code vertex.attributes} lists the vertex attributes as {@code <name>:<format>} in shader location order,
 *       starting at location 0. They are packed one after another in a single vertex buffer. The optional
 *       {@code vertex.stride} is the byte size of one vertex; it defaults to the packed size, rounded up to a
 *       multiple of 4.</li>
 * </ul>
 *
 * <p>The framework's own preamble is named {@value #BUILT_IN}. It ships inside the plugin and can be replaced by a
 * copy with the same name on the game's class path.
 */
public final class Contract {

  /** The folder, inside a jar or resource folder, that holds preambles. */
  public static final String FOLDER = "META-INF/shaders/preambles/";

  /** The name of the framework's own preamble, used by every shader that does not pick another one. */
  public static final String BUILT_IN = "flixel";

  /** The stage flag of a binding visible to the vertex stage. */
  public static final int VERTEX = 1;

  /** The stage flag of a binding visible to the fragment stage. */
  public static final int FRAGMENT = 2;

  private static final String ROOT = "/org/flixelgdx/gradle/shader/preambles/";
  private static final String BINDING_PREFIX = "framework.binding.";
  private static final Pattern VERTEX_FORMAT = Pattern.compile("(float|uint|sint|unorm|snorm)(8|16|32)(?:x([234]))?");
  private static final Set<String> KINDS = Set.of("uniform", "storage", "read_only_storage", "texture_2d",
      "texture_2d_array", "texture_cube", "texture_3d", "texture_depth_2d", "sampler", "sampler_non_filtering",
      "sampler_comparison");
  private static final int MAX_GROUPS = 4;

  final String name;
  final String preamble;
  final String fragmentEntry;
  final String vertexEntry;
  final String defaultVertexEntry;
  final Binding[] frameworkBindings;
  final String[] attributeFormats;
  final int[] attributeOffsets;
  final int preambleLines;
  final int frameworkGroup;
  final int shaderGroup;
  final int shaderBinding;
  final int vertexStride;

  private Contract(String name, String preamble, Properties p) {
    this.name = name;
    this.preamble = preamble;
    this.fragmentEntry = text(p, "entry.fragment");
    this.vertexEntry = text(p, "entry.vertex");
    this.defaultVertexEntry = text(p, "entry.defaultVertex");
    this.frameworkGroup = number(p, "framework.group");
    this.shaderGroup = number(p, "shader.group");
    this.shaderBinding = number(p, "shader.binding");
    if (frameworkGroup == shaderGroup) {
      throw problem(" uses bind group " + shaderGroup + " for both the framework and the shader");
    }
    if (frameworkGroup >= MAX_GROUPS || shaderGroup >= MAX_GROUPS) {
      throw problem(" uses a bind group above " + (MAX_GROUPS - 1));
    }
    this.frameworkBindings = bindings(p);

    String list = p.getProperty("vertex.attributes", "").trim();
    String[] parts = list.isEmpty() ? new String[0] : list.split(",");
    this.attributeFormats = new String[parts.length];
    this.attributeOffsets = new int[parts.length];
    int offset = 0;
    for (int i = 0; i < parts.length; i++) {
      String part = parts[i].trim();
      int colon = part.indexOf(':');
      if (colon <= 0) {
        throw problem(" has a vertex attribute without a name and a format: \"" + part + "\"");
      }
      String format = part.substring(colon + 1).trim().toLowerCase(Locale.ROOT);
      int size = formatSize(format);
      if (size == 0) {
        throw problem(" has an unknown vertex format: \"" + format + "\"");
      }
      if (offset % Math.min(4, size) != 0) {
        throw problem(" places the vertex attribute \"" + part + "\" at byte " + offset + ", which is not aligned");
      }
      attributeFormats[i] = format;
      attributeOffsets[i] = offset;
      offset += size;
    }
    this.vertexStride = p.getProperty("vertex.stride") == null ? (offset + 3) / 4 * 4 : number(p, "vertex.stride");
    if (vertexStride < offset || vertexStride % 4 != 0) {
      throw problem(" has a vertex stride of " + vertexStride + ", but it must be a multiple of 4 and at least "
          + offset);
    }
    // The assembled text is preamble + '\n' + user source, so user line 1 is this many lines further down.
    this.preambleLines = SourceText.countNewlines(preamble) + 1;
  }

  /**
   * Builds a contract from the text of a preamble's two files.
   *
   * @param name The preamble's name, which is its file name without the extension.
   * @param preamble The text of {@code <name>.wgsl}.
   * @param properties The text of {@code <name>.properties}.
   * @return The contract.
   * @throws IllegalArgumentException if the properties are missing a value or hold one that makes no sense.
   */
  public static Contract parse(String name, String preamble, String properties) {
    Properties p = new Properties();
    try {
      p.load(new StringReader(properties));
    } catch (IOException | IllegalArgumentException e) {
      throw new IllegalArgumentException("The " + name + " preamble's properties could not be read: "
          + e.getMessage(), e);
    }
    return new Contract(name, preamble, p);
  }

  /**
   * Reads one file of the framework's own preamble from the plugin's resources.
   *
   * @param extension {@code wgsl} or {@code properties}.
   * @return The text of the file.
   * @throws IllegalStateException if the plugin is missing the file.
   */
  public static String readBuiltIn(String extension) {
    String file = BUILT_IN + "." + extension;
    try (InputStream in = Contract.class.getResourceAsStream(ROOT + file)) {
      if (in == null) {
        throw new IllegalStateException("The plugin is missing " + file + ".");
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new IllegalStateException("Could not read " + file + ".", e);
    }
  }

  /**
   * Picks the preamble a shader is checked against, from the folder it sits in.
   *
   * <p>A shader whose first folder has the name of a known preamble uses that preamble. Every other shader,
   * including those directly in the source folder and those in a folder that matches no preamble, uses
   * {@value #BUILT_IN}.
   *
   * @param shaderPath The shader's path relative to the source folder, with {@code /} separators.
   * @param names The names of the known preambles.
   * @return The name of the preamble to use.
   */
  public static String select(String shaderPath, Collection<String> names) {
    int slash = shaderPath.indexOf('/');
    if (slash > 0) {
      String folder = shaderPath.substring(0, slash);
      if (names.contains(folder)) {
        return folder;
      }
    }
    return BUILT_IN;
  }

  /**
   * Returns the byte size of a vertex format.
   *
   * @param format A lowercase vertex format name, such as {@code float32x2} or {@code unorm8x4}.
   * @return The size in bytes, or {@code 0} when the name is not a vertex format.
   */
  public static int formatSize(String format) {
    Matcher m = VERTEX_FORMAT.matcher(format);
    if (!m.matches()) {
      return 0;
    }
    int bits = Integer.parseInt(m.group(2));
    int count = m.group(3) == null ? 1 : Integer.parseInt(m.group(3));
    if ((m.group(1).equals("float") && bits == 8) || (count == 3 && bits != 32)) {
      return 0;
    }
    return bits / 8 * count;
  }

  /**
   * Builds the full module text for a shader file, exactly like {@code FlixelWgsl.assemble(...)}.
   *
   * @param userSource The text of the shader file.
   * @return The preamble, a line break, and the file.
   */
  String assemble(String userSource) {
    return new StringBuilder(preamble.length() + userSource.length() + 1)
        .append(preamble).append('\n').append(userSource).toString();
  }

  private Binding[] bindings(Properties p) {
    List<Binding> found = new ArrayList<>();
    for (String key : p.stringPropertyNames()) {
      if (!key.startsWith(BINDING_PREFIX)) {
        continue;
      }
      int binding = parseNumber(key, key.substring(BINDING_PREFIX.length()));
      String[] words = p.getProperty(key).trim().split("\\s+");
      String kind = words[0].toLowerCase(Locale.ROOT);
      if (!KINDS.contains(kind)) {
        throw problem(" has an unknown binding kind for " + key + ": \"" + words[0] + "\"");
      }
      int minSize = 0;
      int stages = 0;
      for (int i = 1; i < words.length; i++) {
        String word = words[i].toLowerCase(Locale.ROOT);
        if (word.equals("vertex")) {
          stages |= VERTEX;
        } else if (word.equals("fragment")) {
          stages |= FRAGMENT;
        } else {
          minSize = parseNumber(key, word);
        }
      }
      found.add(new Binding(binding, kind, minSize, stages == 0 ? VERTEX | FRAGMENT : stages));
    }
    found.sort(Comparator.comparingInt(Binding::binding));
    return found.toArray(new Binding[0]);
  }

  private String text(Properties p, String key) {
    String value = p.getProperty(key);
    if (value == null || value.isBlank()) {
      throw problem("'s properties have no value for " + key);
    }
    return value.trim();
  }

  private int number(Properties p, String key) {
    return parseNumber(key, text(p, key));
  }

  private int parseNumber(String key, String value) {
    try {
      int n = Integer.parseInt(value.trim());
      if (n >= 0) {
        return n;
      }
    } catch (NumberFormatException e) {
      // Reported below, with the same message as a negative number.
    }
    throw problem("'s properties have \"" + value + "\" for " + key + ", which is not a whole number of 0 or more");
  }

  // Builds the exception for a bad preamble; the text continues the sentence "The <name> preamble".
  private IllegalArgumentException problem(String rest) {
    return new IllegalArgumentException("The " + name + " preamble" + rest + ".");
  }

  /**
   * One binding of the framework's bind group.
   *
   * @param binding The binding index.
   * @param kind The binding kind, such as {@code uniform} or {@code texture_2d}.
   * @param minSize The smallest buffer size in bytes, or {@code 0} for none.
   * @param stages The stages that see it, a mix of {@link #VERTEX} and {@link #FRAGMENT}.
   */
  record Binding(int binding, String kind, int minSize, int stages) {
  }
}
