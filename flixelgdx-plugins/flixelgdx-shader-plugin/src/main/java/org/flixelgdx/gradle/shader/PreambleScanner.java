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
package org.flixelgdx.gradle.shader;

import org.flixelgdx.gradle.shader.worker.Contract;
import org.gradle.api.GradleException;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Finds the preambles that jars and resource folders ship in {@value Contract#FOLDER}.
 *
 * <p>A preamble is a {@code <name>.wgsl} file with a {@code <name>.properties} file next to it. The scanner looks
 * at every jar and folder in the order given, like a class loader does, so when two of them ship a preamble with
 * the same name, the first one wins.
 */
final class PreambleScanner {

  private static final String WGSL = ".wgsl";
  private static final String PROPERTIES = ".properties";

  private PreambleScanner() {}

  /**
   * Collects the preambles of a list of jars and folders.
   *
   * @param roots The jars and folders, in class path order. Files that are not jars and missing folders are skipped.
   * @return The preambles by name, in the order they were found.
   * @throws GradleException if a preamble has no properties file next to it, or a jar cannot be read.
   */
  static Map<String, Found> scan(Iterable<File> roots) {
    Map<String, Found> found = new LinkedHashMap<>();
    for (File root : roots) {
      if (root.isDirectory()) {
        scanFolder(root, found);
      } else if (root.isFile() && (root.getName().endsWith(".jar") || root.getName().endsWith(".zip"))) {
        scanJar(root, found);
      }
    }
    return found;
  }

  private static void scanFolder(File root, Map<String, Found> found) {
    File folder = new File(root, Contract.FOLDER);
    String[] files = folder.list();
    if (files == null) {
      return;
    }
    List<String> names = new ArrayList<>();
    for (String file : files) {
      if (file.endsWith(WGSL) && new File(folder, file).isFile()) {
        names.add(file.substring(0, file.length() - WGSL.length()));
      }
    }
    Collections.sort(names);
    for (String name : names) {
      if (found.containsKey(name)) {
        continue;
      }
      File wgsl = new File(folder, name + WGSL);
      File properties = new File(folder, name + PROPERTIES);
      if (!properties.isFile()) {
        throw missingProperties(wgsl.getPath(), name);
      }
      try {
        found.put(name, new Found(Files.readString(wgsl.toPath(), StandardCharsets.UTF_8),
            Files.readString(properties.toPath(), StandardCharsets.UTF_8), wgsl.getPath()));
      } catch (IOException e) {
        throw new GradleException("Could not read the preamble " + wgsl + ": " + e.getMessage(), e);
      }
    }
  }

  private static void scanJar(File jar, Map<String, Found> found) {
    try (ZipFile zip = new ZipFile(jar)) {
      List<String> names = new ArrayList<>();
      Enumeration<? extends ZipEntry> entries = zip.entries();
      while (entries.hasMoreElements()) {
        String entry = entries.nextElement().getName();
        if (entry.startsWith(Contract.FOLDER) && entry.endsWith(WGSL)
            && entry.indexOf('/', Contract.FOLDER.length()) < 0) {
          names.add(entry.substring(Contract.FOLDER.length(), entry.length() - WGSL.length()));
        }
      }
      Collections.sort(names);
      for (String name : names) {
        if (found.containsKey(name)) {
          continue;
        }
        String origin = jar.getPath() + "!/" + Contract.FOLDER + name + WGSL;
        ZipEntry properties = zip.getEntry(Contract.FOLDER + name + PROPERTIES);
        if (properties == null) {
          throw missingProperties(origin, name);
        }
        found.put(name, new Found(read(zip, zip.getEntry(Contract.FOLDER + name + WGSL)), read(zip, properties),
            origin));
      }
    } catch (IOException e) {
      throw new GradleException("Could not look for preambles in " + jar + ": " + e.getMessage(), e);
    }
  }

  private static String read(ZipFile zip, ZipEntry entry) throws IOException {
    try (InputStream in = zip.getInputStream(entry)) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private static GradleException missingProperties(String origin, String name) {
    return new GradleException("The preamble " + origin + " has no " + name + PROPERTIES + " next to it.");
  }

  /**
   * One preamble found on the class path.
   *
   * @param wgsl The text of {@code <name>.wgsl}.
   * @param properties The text of {@code <name>.properties}.
   * @param origin Where the preamble was found, for messages.
   */
  record Found(String wgsl, String properties, String origin) {
  }
}
