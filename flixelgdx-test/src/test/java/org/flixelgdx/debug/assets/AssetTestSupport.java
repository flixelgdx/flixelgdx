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
package org.flixelgdx.debug.assets;

import org.flixelgdx.asset.FlixelAsset;
import org.flixelgdx.debug.remote.FlixelDebugProtocol;
import org.flixelgdx.debug.ui.FlixelDebugLabel;
import org.flixelgdx.debug.ui.FlixelDebugPanel;
import org.flixelgdx.debug.ui.FlixelDebugWidget;
import org.flixelgdx.debug.ui.UiTestSupport;
import org.flixelgdx.debug.ui.UiTestSupport.Node;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AssetTestSupport {

  private AssetTestSupport() {}

  public static Node render(FlixelDebugWidget<?> view) {
    FlixelDebugPanel panel = view.getPanel();
    if (panel == null) {
      panel = new FlixelDebugPanel("test", "Test", view);
    }
    return UiTestSupport.tree(panel);
  }

  public static Node find(Node node, String name) {
    if (name.equals(node.name())) {
      return node;
    }
    for (Node child : node.children()) {
      Node found = find(child, name);
      if (found != null) {
        return found;
      }
    }
    return null;
  }

  public static List<Node> ofType(Node node, int type) {
    List<Node> out = new ArrayList<>();
    collect(node, type, out);
    return out;
  }

  public static Map<String, Object> rows(Node node) {
    Map<String, Object> out = new LinkedHashMap<>();
    for (Node grid : ofType(node, FlixelDebugProtocol.WIDGET_PROPERTIES)) {
      List<?> sections = (List<?>) grid.props().get(FlixelDebugProtocol.PROP_SECTIONS);
      if (sections == null) {
        continue;
      }
      for (Object section : sections) {
        for (Object row : (List<?>) ((List<?>) section).get(2)) {
          List<?> cells = (List<?>) row;
          out.put((String) cells.get(0), cells.get(1));
        }
      }
    }
    return out;
  }

  public static String text(Node node) {
    Object text = node.props().get(FlixelDebugProtocol.PROP_TEXT);
    return text == null ? "" : text.toString();
  }

  private static void collect(Node node, int type, List<Node> out) {
    if (node.type() == type) {
      out.add(node);
    }
    for (Node child : node.children()) {
      collect(child, type, out);
    }
  }

  public static class TestAsset<T> implements FlixelAsset<T> {

    public T content;
    public final String path;
    public int refs;
    public boolean loaded = true;

    public TestAsset(String path, T content) {
      this.path = path;
      this.content = content;
    }

    @NotNull
    @Override
    public String getPath() {
      return path;
    }

    @NotNull
    @Override
    public T get() {
      if (!loaded) {
        throw new IllegalStateException("not loaded");
      }
      return content;
    }

    @Override
    public boolean isLoaded() {
      return loaded;
    }

    @Override
    public int getRefCount() {
      return refs;
    }

    @NotNull
    @Override
    public FlixelAsset<T> retain() {
      refs++;
      return this;
    }

    @NotNull
    @Override
    public FlixelAsset<T> release() {
      refs--;
      return this;
    }
  }

  public static class RecordingViewer implements FlixelDebugAssetViewer {

    public final List<String> calls = new ArrayList<>();
    public final String kind;
    public final Class<?> type;
    public FlixelDebugWidget<?> view;
    public FlixelAsset<?> shownAsset;
    public Object shownContent;
    public long bytes = -1L;
    public int creates;
    public int updates;
    public boolean failShow;

    public RecordingViewer(String kind, Class<?> type) {
      this.kind = kind;
      this.type = type;
    }

    @Override
    public boolean accepts(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
      return type.isInstance(content);
    }

    @NotNull
    @Override
    public FlixelDebugWidget<?> createView() {
      creates++;
      view = new FlixelDebugLabel(kind).setName("view." + kind);
      return view;
    }

    @Override
    public void show(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
      calls.add("show " + asset.getPath());
      if (failShow) {
        throw new IllegalStateException("broken viewer");
      }
      shownAsset = asset;
      shownContent = content;
    }

    @Override
    public void hide() {
      calls.add("hide");
      shownAsset = null;
      shownContent = null;
    }

    @Override
    public void update(float elapsed) {
      updates++;
    }

    @Override
    public long getBytes(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
      return bytes;
    }

    @NotNull
    @Override
    public String getKind() {
      return kind;
    }
  }
}
