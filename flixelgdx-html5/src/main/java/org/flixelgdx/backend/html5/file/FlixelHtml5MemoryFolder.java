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
package org.flixelgdx.backend.html5.file;

import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.collections.FlixelMap;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.file.FlixelFilePickerHelpers;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A read-only folder {@link FlixelFile} whose contents already live in memory.
 *
 * <p>When the user picks a folder, the browser does not hand over the folder itself. It hands over a
 * flat pile of files, each labeled with where it came from, such as {@code "songs/rock/intro.ogg"}.
 * {@link #fromFiles(String[], byte[][])} sorts that pile back into folders, like refiling loose papers
 * by the label on each one, so {@link #list()} behaves the way it does on other platforms.
 *
 * <p>Since the browser only reports files, folders without any files in them are missing.
 */
public class FlixelHtml5MemoryFolder implements FlixelFile {

  @NotNull
  private final String path;

  @NotNull
  private final FlixelArray<FlixelFile> children = new FlixelArray<>(FlixelFile[]::new);

  /** The folder the user picked, which is this one for the topmost folder. */
  @NotNull
  private final FlixelHtml5MemoryFolder root;

  private FlixelHtml5MemoryFolder(String path, @Nullable FlixelHtml5MemoryFolder root) {
    this.path = path;
    this.root = root != null ? root : this;
  }

  /**
   * Rebuilds the chosen folder from the files the browser reported.
   *
   * @param paths The path of each file, starting with the chosen folder's name and using forward
   *     slashes. Entries that are not inside a folder are skipped.
   * @param data The contents of each file, in the same order; the arrays are kept, not copied.
   * @return The chosen folder, or {@code null} if there were no files to build it from.
   */
  @Nullable
  public static FlixelHtml5MemoryFolder fromFiles(@NotNull String[] paths, byte @NotNull [][] data) {
    FlixelMap<String, FlixelHtml5MemoryFolder> folders = new FlixelMap<>();
    FlixelHtml5MemoryFolder root = null;
    for (int i = 0; i < paths.length; i++) {
      String path = paths[i];
      int slash = path.lastIndexOf('/');
      if (slash <= 0) {
        continue;
      }
      FlixelHtml5MemoryFolder folder = folderAt(path.substring(0, slash), folders);
      folder.children.add(new FlixelHtml5MemoryFile(path, data[i], folder.root));
      if (root == null) {
        root = folders.get(path.substring(0, path.indexOf('/')));
      }
    }
    return root;
  }

  /** Finds the folder at a path, creating it and any missing parents. */
  private static FlixelHtml5MemoryFolder folderAt(String path, FlixelMap<String, FlixelHtml5MemoryFolder> folders) {
    FlixelHtml5MemoryFolder folder = folders.get(path);
    if (folder == null) {
      int slash = path.lastIndexOf('/');
      FlixelHtml5MemoryFolder parent = slash > 0 ? folderAt(path.substring(0, slash), folders) : null;
      folder = new FlixelHtml5MemoryFolder(path, parent != null ? parent.root : null);
      folders.put(path, folder);
      if (parent != null) {
        parent.children.add(folder);
      }
    }
    return folder;
  }

  @Override
  @NotNull
  public FlixelFile withPath(@NotNull String other) {
    return FlixelFilePickerHelpers.find(root, other);
  }

  @Override
  public boolean exists() {
    return true;
  }

  @Override
  @NotNull
  public FlixelFile[] list() {
    FlixelFile[] out = new FlixelFile[children.getSize()];
    for (int i = 0; i < out.length; i++) {
      out[i] = children.get(i);
    }
    return out;
  }

  @Override
  public boolean isDirectory() {
    return true;
  }

  @Override
  @NotNull
  public String getPath() {
    return path;
  }

  @Override
  @NotNull
  public String getName() {
    return path.substring(path.lastIndexOf('/') + 1);
  }
}
