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
package org.flixelgdx.backend.android.file;

import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.file.FlixelFilePickerHelpers;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

/**
 * A read-only folder {@link FlixelFile} the user chose in the system folder picker.
 *
 * <p>Android does not reveal a real path for a chosen folder. It hands over a "tree" URI, which works
 * like a visitor badge: it opens every room inside that one building and nothing outside it. This class
 * uses the badge to look up the folder's children, so {@link #list()} behaves the way it does for a
 * normal folder on disk. Child files are {@link FlixelAndroidUriFile} instances, and child folders are
 * more instances of this class.
 *
 * <p>Every call to {@link #list()} and {@link #exists()} asks the app that provides the folder, which
 * can be slow for large or cloud-backed folders. Call them while loading, not every frame, and keep the
 * returned array if you need it again.
 */
public class FlixelAndroidFolder implements FlixelFile {

  private static final String[] CHILD_COLUMNS = {
      Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE
  };

  private static final String[] NAME_COLUMN = { Document.COLUMN_DISPLAY_NAME };

  @NotNull
  private final ContentResolver resolver;

  @NotNull
  private final Uri tree;

  @NotNull
  private final Uri uri;

  @NotNull
  private final String id;

  @NotNull
  private final String name;

  @NotNull
  private final String path;

  /** The folder the user picked, which is this one for the topmost folder. */
  @NotNull
  private final FlixelAndroidFolder root;

  /**
   * Creates a handle for the folder the user chose.
   *
   * @param resolver The resolver used to look inside the folder.
   * @param tree The tree URI returned by the folder picker.
   */
  public FlixelAndroidFolder(@NotNull ContentResolver resolver, @NotNull Uri tree) {
    this.resolver = resolver;
    this.tree = tree;
    this.id = DocumentsContract.getTreeDocumentId(tree);
    this.uri = DocumentsContract.buildDocumentUriUsingTree(tree, id);
    String found = queryName(resolver, uri);
    this.name = found != null ? found : id;
    this.path = name;
    this.root = this;
  }

  private FlixelAndroidFolder(FlixelAndroidFolder parent, String id, String name) {
    this.resolver = parent.resolver;
    this.tree = parent.tree;
    this.id = id;
    this.uri = DocumentsContract.buildDocumentUriUsingTree(tree, id);
    this.name = name;
    this.path = parent.path + '/' + name;
    this.root = parent.root;
  }

  @Override
  @NotNull
  public FlixelFile withPath(@NotNull String other) {
    return FlixelFilePickerHelpers.find(root, other);
  }

  @Override
  public boolean exists() {
    return queryName(resolver, uri) != null;
  }

  @Override
  @NotNull
  public FlixelFile[] list() {
    Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id);
    try (Cursor cursor = resolver.query(children, CHILD_COLUMNS, null, null, null)) {
      if (cursor == null) {
        return new FlixelFile[0];
      }
      FlixelFile[] out = new FlixelFile[cursor.getCount()];
      int count = 0;
      while (count < out.length && cursor.moveToNext()) {
        String childId = cursor.getString(0);
        String childName = cursor.isNull(1) ? childId : cursor.getString(1);
        if (Document.MIME_TYPE_DIR.equals(cursor.getString(2))) {
          out[count++] = new FlixelAndroidFolder(this, childId, childName);
        } else {
          long size = cursor.isNull(3) ? -1L : cursor.getLong(3);
          Uri child = DocumentsContract.buildDocumentUriUsingTree(tree, childId);
          out[count++] = new FlixelAndroidUriFile(resolver, child, childName, path + '/' + childName, size, root);
        }
      }
      if (count == out.length) {
        return out;
      }
      FlixelFile[] trimmed = new FlixelFile[count];
      System.arraycopy(out, 0, trimmed, 0, count);
      return trimmed;
    } catch (RuntimeException e) {
      // The folder was removed, or the user revoked access to it.
      return new FlixelFile[0];
    }
  }

  @Nullable
  private static String queryName(ContentResolver resolver, Uri uri) {
    try (Cursor cursor = resolver.query(uri, NAME_COLUMN, null, null, null)) {
      return cursor != null && cursor.moveToFirst() ? cursor.getString(0) : null;
    } catch (RuntimeException e) {
      return null;
    }
  }

  @Override
  public boolean isDirectory() {
    return true;
  }

  /**
   * Returns the path relative to where the chosen folder lives, such as {@code "songs/rock"}.
   *
   * @return The path, starting with the chosen folder's own name.
   */
  @Override
  @NotNull
  public String getPath() {
    return path;
  }

  @Override
  @NotNull
  public String getAbsolutePath() {
    return uri.toString();
  }

  @Override
  @NotNull
  public String getName() {
    return name;
  }

  @Override
  @NotNull
  public Object getNativeHandle() {
    return uri;
  }
}
