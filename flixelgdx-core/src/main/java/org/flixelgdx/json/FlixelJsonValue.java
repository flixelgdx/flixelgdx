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
package org.flixelgdx.json;

import org.flixelgdx.collections.FlixelArray;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Objects;

/// One node of a parsed JSON document: an object, array, string, number, boolean, or null.
///
/// Produced by [FlixelJson#parse(String)]. The API is navigation-friendly for game
/// data: children are reachable by name or index, and every typed getter has an overload with a
/// default so missing fields read cleanly:
///
/// ```java
/// FlixelJsonValue root = FlixelJson.parse(file.readString());
/// int width = root.getInt("frameWidth", 32);
/// for (FlixelJsonValue frame : root.get("frames")) {
///   String name = frame.getString("name", "");
/// }
/// ```
///
/// ## Setting values on an existing object
///
/// If you need to change an existing object, there's plenty of ways to do so, with support for
/// all node types.
///
/// For the singular, regular set methods (such as [#set(String)]), they **completely erase the
/// entire object and replace the existing object's values with the other one's**.
///
/// ```java
/// value.set(true);  // Kind changes to BOOL.
/// value.set(67);  // Kind changes to NUMBER.
/// value.set("Hello, world!");  // Kind changes to STRING.
/// value.set(otherValue);  // Kind is whatever the other object's was.
/// ```
///
/// For arrays, there are multiple helper methods to manipulate the JSON object. Note that if the
/// JSON object's kind isn't `ARRAY`, then those methods will throw an exception.
///
/// ```java
/// value.add(21);  // Adds the number/long 21 to the array.
/// value.add(otherValue);  // Adds another JSON value to the array.
/// value.insert(2, true);  // Inserts the boolean true at the third index of this array.
/// ```
///
/// For objects, you can set a value to a specific key. Similar to array nodes, if the current
/// object isn't an object, an exception will be thrown when attempting to use these methods.
///
/// ```java
/// value.set("name", "stringdotjar");  // Key "name" is now "sringdotjar".
/// value.set("position", positionJson);  // Key "position" is now the provided JSON object.
/// ```
///
/// The DOM is deliberately reflection-free so it works identically on TeaVM and native
/// images with no configuration.
///
/// @author stringdotjar
public final class FlixelJsonValue implements Iterable<FlixelJsonValue> {

  /// The number payload when [`kind`][#getKind()] is [Kind#NUMBER].
  private double numberValue;

  @NotNull
  private Kind kind;

  /// The string payload when [`kind`][#getKind()] is [Kind#STRING].
  @Nullable
  private String stringValue;

  /// The field name of this value inside its parent object, or `null`.
  @Nullable
  private String name;

  /// Child values for objects and arrays.
  @Nullable
  private FlixelArray<FlixelJsonValue> children;

  /// The boolean payload when [`kind`][#getKind()] is [Kind#BOOL].
  private boolean boolValue;

  FlixelJsonValue(@NotNull Kind kind) {
    this.kind = kind;
  }

  /// Creates a [String] value of kind [`STRING`][Kind#STRING].
  ///
  /// @param value The [String] to create a new [FlixelJsonValue] of.
  /// @return This [FlixelJsonValue].
  public static FlixelJsonValue ofString(@Nullable String value) {
    FlixelJsonValue v = new FlixelJsonValue(Kind.STRING);
    v.stringValue = value;
    return v;
  }

  /// Creates a number value of kind [`double`][Kind#NUMBER], using a double.
  ///
  /// @param value The double to create a new [FlixelJsonValue] of.
  /// @return This [FlixelJsonValue].
  public static FlixelJsonValue ofNumber(double value) {
    FlixelJsonValue v = new FlixelJsonValue(Kind.NUMBER);
    v.numberValue = value;
    return v;
  }

  /// Creates a boolean value of kind [`BOOL`][Kind#BOOL].
  ///
  /// @param value The boolean to create a new [FlixelJsonValue] of.
  /// @return This [FlixelJsonValue].
  public static FlixelJsonValue ofBool(boolean value) {
    FlixelJsonValue v = new FlixelJsonValue(Kind.BOOL);
    v.boolValue = value;
    return v;
  }

  /// Creates a null value of kind [`NULL`][Kind#NULL].
  ///
  /// @return This [FlixelJsonValue].
  public static FlixelJsonValue ofNull() {
    return new FlixelJsonValue(Kind.NULL);
  }

  void addChild(@NotNull FlixelJsonValue child) {
    if (children == null) {
      children = new FlixelArray<>(8);
    }
    children.add(child);
  }

  void setName(@Nullable String name) {
    this.name = name;
  }

  /// Returns what kind of JSON node this is.
  ///
  /// @return The [Kind] enum constant identifying this node's type.
  @NotNull
  public Kind getKind() {
    return kind;
  }

  /// Returns this value's field name inside its parent object, or `null` for array
  /// elements and the root.
  ///
  /// @return The field name, or `null` when this node is an array element or the root.
  @Nullable
  public String getName() {
    return name;
  }

  /// Returns `true` for object nodes.
  ///
  /// @return `true` when this node holds a JSON object.
  public boolean isObject() {
    return kind == Kind.OBJECT;
  }

  /// Returns `true` for array nodes.
  ///
  /// @return `true` when this node holds a JSON array.
  public boolean isArray() {
    return kind == Kind.ARRAY;
  }

  /// Returns `true` for JSON `null` nodes.
  ///
  /// @return `true` when this node represents a JSON `null` value.
  public boolean isNull() {
    return kind == Kind.NULL;
  }

  /// Returns the number of children for objects and arrays, or `0` otherwise.
  ///
  /// @return The child count, or `0` when this is not a container node.
  public int getSize() {
    return children != null ? children.getSize() : 0;
  }

  /// Looks a child up by field name.
  ///
  /// @param childName The field name.
  /// @return The child, or `null` when absent.
  @Nullable
  public FlixelJsonValue get(@NotNull String childName) {
    if (children == null) {
      return null;
    }
    for (int i = 0; i < children.getSize(); i++) {
      FlixelJsonValue child = children.get(i);
      if (childName.equals(child.name)) {
        return child;
      }
    }
    return null;
  }

  /// Looks a child up by index.
  ///
  /// @param index The child index.
  /// @return The child, or `null` when out of range.
  @Nullable
  public FlixelJsonValue get(int index) {
    if (children == null || index < 0 || index >= children.getSize()) {
      return null;
    }
    return children.get(index);
  }

  /// Returns whether an object child with the given name exists.
  ///
  /// @param childName The field name.
  /// @return `true` when present.
  public boolean has(@NotNull String childName) {
    return get(childName) != null;
  }

  /// Sets a [String] value directly for this value.
  ///
  /// @param value The new [String] to replace with.
  /// @see #set(FlixelJsonValue)
  public void set(@Nullable String value) {
    set(ofString(value));
  }

  /// Sets a number value directly for this value.
  ///
  /// @param value The new double/number to replace with, using a double.
  /// @see #set(FlixelJsonValue)
  public void set(double value) {
    set(ofNumber(value));
  }

  /// Sets a number value directly for this value.
  ///
  /// @param value The new boolean to replace with.
  /// @see #set(FlixelJsonValue)
  public void set(boolean value) {
    set(ofBool(value));
  }

  /// Sets a new value for this object directly, using another [FlixelJsonValue].
  ///
  /// This method works for any node [kind][Kind], so long it isn't [`null`][Kind#NULL].
  /// If it _is_ `null`, this method will throw an [IllegalArgumentException].
  ///
  /// For [objects][Kind#OBJECT], all of its original child nodes (meaning the keys and values)
  /// will be **completely replaced with the other value's nodes**. For [arrays][Kind#ARRAY],
  /// **all values will be cleared and replaced with the other array's values**.
  ///
  /// If for any reason you need to, you can also call one of the `of*` methods and convert a
  /// regular value into a [FlixelJsonValue]. Although you shouldn't ever need to do this, as the
  /// other `set` overloads already do this for you.
  ///
  /// Example:
  /// ```java
  /// // Automatically creates an object from the boolean.
  /// value.set(FlixelJsonValue.ofBool(true));
  /// ```
  ///
  /// @param value The other [FlixelJsonValue] to replace this object's value with. Automatically
  ///     replaces all of this object's children with the other object's. Can be `null`.
  /// @throws IllegalArgumentException If this [FlixelJsonValue]'s [kind][Kind] is
  ///     [`NULL`][Kind#NULL].
  /// @see #set(String)
  /// @see #set(double)
  /// @see #set(boolean)
  public void set(@Nullable FlixelJsonValue value) {
    if (value == null) {
      kind = Kind.NULL;
      stringValue = null;
      numberValue = 0;
      boolValue = false;
      clearChildren();
      return;
    }
    kind = value.kind;
    switch (kind) {
      case NUMBER -> {
        numberValue = value.numberValue;
        stringValue = null;
        boolValue = false;
        clearChildren();
      }
      case BOOL -> {
        boolValue = value.boolValue;
        stringValue = null;
        numberValue = 0;
        clearChildren();
      }
      case STRING -> {
        stringValue = value.stringValue;
        numberValue = 0;
        boolValue = false;
        clearChildren();
      }
      case OBJECT -> {
        stringValue = null;
        numberValue = 0;
        boolValue = false;
        clearChildren();
        if (value.children != null) {
          for (int i = 0; i < value.children.getSize(); i++) {
            addChild(value.children.get(i));
          }
        }
      }
      case ARRAY -> {
        stringValue = null;
        numberValue = 0;
        boolValue = false;
        clearChildren();
        if (value.children != null) {
          for (int i = 0; i < value.children.getSize(); i++) {
            FlixelJsonValue element = value.children.get(i);
            element.setName(null);
            addChild(element);
          }
        }
      }
      case NULL -> throw new IllegalArgumentException("Cannot assign anything for a JSON value " +
          "that is of kind \"" + Kind.NULL + "\".");
    }
  }

  /// Sets a [String] value at a specific index if this value's kind is [`ARRAY`][Kind#ARRAY].
  ///
  /// @param index The index to replace the new value at.
  /// @param value The new [String] to replace with.
  /// @see #set(int, FlixelJsonValue)
  public void set(int index, @Nullable String value) {
    set(index, ofString(value));
  }

  /// Sets a number value at a specific index if this value's kind is [`ARRAY`][Kind#ARRAY].
  ///
  /// @param index The index to replace the new value at, using a double.
  /// @param value The new double/number to replace with.
  /// @see #set(int, FlixelJsonValue)
  public void set(int index, double value) {
    set(index, ofNumber(value));
  }

  /// Sets a boolean value at a specific index if this values kind is [`ARRAY`][Kind#ARRAY].
  ///
  /// @param index The index to replace the new value at.
  /// @param value The new boolean to replace with.
  /// @see #set(int, FlixelJsonValue)
  public void set(int index, boolean value) {
    set(index, ofBool(value));
  }

  /// Replaces a value at a specific index, if this [FlixelJsonValue] is an [array][Kind#ARRAY].
  ///
  /// If this object is _not_ an [array][Kind#ARRAY], then this method will throw an
  /// [IllegalStateException].
  ///
  /// If for any reason you need to, you can also call one of the `of*` methods and convert a
  /// regular value into a [FlixelJsonValue]. Although you shouldn't ever need to do this, as the
  /// other `set` overloads already do this for you.
  ///
  /// Example:
  /// ```java
  /// // Automatically creates an object from the boolean.
  /// value.set(2, FlixelJsonValue.ofBool(true));
  /// ```
  ///
  /// @param index The index of the value to replace with the new one.
  /// @param value The new value to replace the existing one. Can be `null`.
  /// @throws IllegalStateException If this object's kind is not an [array][Kind#ARRAY].
  /// @see #set(int, String)
  /// @see #set(int, double)
  /// @see #set(int, boolean)
  public void set(int index, @Nullable FlixelJsonValue value) {
    if (!isArray()) {
      throw new IllegalStateException(
          "Cannot set indexed element on non-array node of type \"" + kind + "\"");
    }
    FlixelJsonValue replacement = value != null ? value : ofNull();
    replacement.setName(null);
    if (children == null) {
      children = new FlixelArray<>(8);
    }
    if (index < children.getSize()) {
      // Replace in place so callers holding the array keep their element count.
      children.set(index, replacement);
    } else if (index == children.getSize()) {
      addChild(replacement);
    } else {
      throw new IndexOutOfBoundsException(
          "Index " + index + " out of bounds for array of size " + children.getSize());
    }
  }

  /// Sets a new [`String`][String] value for a keyed value, so long as this object's [kind][Kind]
  /// is an [`OBJECT`][Kind#OBJECT].
  ///
  /// @param childName The object key.
  /// @param value The [`String`][String] value. Can be `null`.
  public void set(@NotNull String childName, @Nullable String value) {
    set(childName, ofString(value));
  }

  /// Sets a new number value for a keyed value, so long as this object's [kind][Kind]
  /// is an [`OBJECT`][Kind#OBJECT].
  ///
  /// @param childName The object key.
  /// @param value The number value, using a `double`.
  public void set(@NotNull String childName, double value) {
    set(childName, ofNumber(value));
  }

  /// Sets a new `boolean` value for a keyed value, so long as this object's [kind][Kind]
  /// is an [`OBJECT`][Kind#OBJECT].
  ///
  /// @param childName The object key.
  /// @param value The number value, using a `boolean`.
  public void set(@NotNull String childName, boolean value) {
    set(childName, ofBool(value));
  }

  /// Sets a new number value for a keyed value, so long as this object's [kind][Kind]
  /// is an [`OBJECT`][Kind#OBJECT].
  ///
  /// If for any reason you need to, you can also call one of the `of*` methods and convert a
  /// regular value into a [FlixelJsonValue]. Although you shouldn't ever need to do this, as the
  /// other `set` overloads already do this for you.
  ///
  /// Example:
  /// ```java
  /// // Automatically creates an object from the boolean.
  /// value.set("invincible", FlixelJsonValue.ofBool(true));
  /// ```
  /// @param childName The object key.
  /// @param value The number value, using any [FlixelJsonValue]. Can be `null`.
  /// @throws IllegalStateException If this object's kind isn't an object.
  public void set(@NotNull String childName, @Nullable FlixelJsonValue value) {
    if (!isObject()) {
      throw new IllegalStateException(
          "Cannot set named field on non-object node of type \"" + kind + "\"");
    }
    Objects.requireNonNull(childName, "Object field name cannot be null.");
    FlixelJsonValue entry = value != null ? value : ofNull();
    entry.setName(childName);
    if (children == null) {
      children = new FlixelArray<>(8);
      addChild(entry);
      return;
    }
    for (int i = 0; i < children.getSize(); i++) {
      FlixelJsonValue existing = children.get(i);
      if (childName.equals(existing.name)) {
        children.set(i, entry);
        return;
      }
    }
    addChild(entry);
  }

  /// Removes the child entry with the given key from this object.
  ///
  /// @param childName The object key to remove.
  /// @return `true` if a matching entry was found and removed, `false` otherwise.
  /// @throws IllegalStateException If this node is not an [object][Kind#OBJECT].
  public boolean removeKey(@NotNull String childName) {
    return removeKey(childName, false);
  }

  /// Removes a child entry matching the given key from this object.
  ///
  /// When `removeAll` is `false`, only the first matching key is removed. When `true`, all
  /// entries with that key are removed.
  ///
  /// @param childName The object key to remove.
  /// @param removeAll When `true`, removes every entry with `childName`; when `false`, removes
  ///     only the first match.
  /// @return `true` if at least one matching entry was removed, `false` otherwise.
  /// @throws IllegalStateException If this node is not an [object][Kind#OBJECT].
  public boolean removeKey(@NotNull String childName, boolean removeAll) {
    if (!isObject()) {
      throw new IllegalStateException(
          "Cannot remove key on non-object node of type \"" + kind + "\"");
    }
    Objects.requireNonNull(childName, "Object field name cannot be null.");
    if (children == null || children.getSize() == 0) {
      return false;
    }
    boolean removedAny = false;
    int i = 0;
    while (i < children.getSize()) {
      FlixelJsonValue entry = children.get(i);
      if (childName.equals(entry.name)) {
        children.removeIndex(i);
        removedAny = true;
        if (!removeAll) {
          return true;
        }
      } else {
        i++;
      }
    }
    return removedAny;
  }

  /// Appends a [`null`][Kind#NULL] element to the end of this array.
  ///
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  public void add() {
    add(ofNull());
  }

  /// Appends a [String] element to the end of this array.
  ///
  /// @param value The string value to append. Can be `null`.
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  public void add(@Nullable String value) {
    add(ofString(value));
  }

  /// Appends a numeric element to the end of this array.
  ///
  /// @param value The numeric value to append.
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  public void add(double value) {
    add(ofNumber(value));
  }

  /// Appends a boolean element to the end of this array.
  ///
  /// @param value The boolean value to append.
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  public void add(boolean value) {
    add(ofBool(value));
  }

  /// Appends a [FlixelJsonValue] element to the end of this array.
  ///
  /// A `null` argument is converted to a [`null`][Kind#NULL] node, and the element's field name is
  /// cleared because array entries are unnamed.
  ///
  /// @param value The element to append. Can be `null`.
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  public void add(@Nullable FlixelJsonValue value) {
    ensureArray();
    FlixelJsonValue entry = value != null ? value : ofNull();
    entry.setName(null);
    addChild(entry);
  }

  /// Appends every element from another [FlixelJsonValue] array to the end of this array.
  ///
  /// @param values The source array whose elements should be appended.
  /// @throws IllegalArgumentException If `values` is `null` or not an [array][Kind#ARRAY].
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  public void addAll(@NotNull FlixelJsonValue values) {
    ensureArray();
    if (values == null || !values.isArray()) {
      throw new IllegalArgumentException(
          "Cannot add elements from non-array node of type \"" + values.kind + "\"");
    }
    if (values.children == null || values.children.getSize() == 0) {
      return;
    }
    ensureChildren();
    for (int i = 0; i < values.children.getSize(); i++) {
      FlixelJsonValue element = values.children.get(i);
      element.setName(null);
      addChild(element);
    }
  }

  /// Inserts a [String] element at the given index in this array.
  ///
  /// @param index The index at which to insert the element.
  /// @param value The string value to insert. Can be `null`.
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  /// @throws IndexOutOfBoundsException If `index` is out of range.
  public void insert(int index, @Nullable String value) {
    insert(index, ofString(value));
  }

  /// Inserts a numeric element at the given index in this array.
  ///
  /// @param index The index at which to insert the element.
  /// @param value The numeric value to insert.
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  /// @throws IndexOutOfBoundsException If `index` is out of range.
  public void insert(int index, double value) {
    insert(index, ofNumber(value));
  }

  /// Inserts a boolean element at the given index in this array.
  ///
  /// @param index The index at which to insert the element.
  /// @param value The boolean value to insert.
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  /// @throws IndexOutOfBoundsException If `index` is out of range.
  public void insert(int index, boolean value) {
    insert(index, ofBool(value));
  }

  /// Inserts a [FlixelJsonValue] element at the given index in this array, shifting later
  /// elements right.
  ///
  /// A `null` argument is converted to a [`null`][Kind#NULL] node, and the element's field name is
  /// cleared because array entries are unnamed.
  ///
  /// @param index The index at which to insert the element, from `0` to [#getSize()].
  /// @param value The element to insert. Can be `null`.
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  /// @throws IndexOutOfBoundsException If `index` is negative or greater than [#getSize()].
  public void insert(int index, @Nullable FlixelJsonValue value) {
    ensureArray();
    if (index < 0 || index > getSize()) {
      throw new IndexOutOfBoundsException(
          "Index " + index + " out of bounds for array of size " + getSize());
    }
    FlixelJsonValue entry = value != null ? value : ofNull();
    entry.setName(null);
    ensureChildren();
    children.insert(index, entry);
  }

  /// Removes and returns the element at the given index in this array.
  ///
  /// @param index The index of the element to remove, from `0` to [#getSize()] - 1.
  /// @return The removed [FlixelJsonValue].
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  /// @throws IndexOutOfBoundsException If `index` is out of range.
  @NotNull
  public FlixelJsonValue removeIndex(int index) {
    ensureArray();
    if (index < 0 || index >= getSize()) {
      throw new IndexOutOfBoundsException(
          "Index " + index + " out of bounds for array of size " + getSize());
    }
    FlixelJsonValue removed = children.removeIndex(index);
    return removed != null ? removed : ofNull();
  }

  /// Removes the first matching element from this array.
  ///
  /// @param value The element to remove. Can be `null`.
  /// @param identity When `true`, compares references with `==`; when `false`, checks value
  ///     equality for primitives and `null` nodes or reference identity otherwise.
  /// @return `true` if a matching element was removed, `false` otherwise.
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  public boolean removeValue(@Nullable FlixelJsonValue value, boolean identity) {
    ensureArray();
    if (children == null || children.getSize() == 0) {
      return false;
    }
    for (int i = 0; i < children.getSize(); i++) {
      FlixelJsonValue current = children.get(i);
      if (matchesElement(current, value, identity)) {
        children.removeIndex(i);
        return true;
      }
    }
    return false;
  }

  /// Removes and returns the last element in this array.
  ///
  /// @return The former last element.
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  /// @throws IndexOutOfBoundsException If this array is empty.
  @NotNull
  public FlixelJsonValue pop() {
    ensureArray();
    FlixelJsonValue popped = children.pop();
    return popped != null ? popped : ofNull();
  }

  /// Removes all elements from this array.
  ///
  /// @throws IllegalStateException If this node is not an [array][Kind#ARRAY].
  public void clear() {
    ensureArray();
    if (children != null) {
      children.clear();
    }
  }

  /// Returns this node's string payload, or a stringified number/boolean, or `null` for
  /// any other node type.
  ///
  /// @return The string representation of this node's value, or `null` for object, array, and null nodes.
  @Nullable
  public String asString() {
    return switch (kind) {
      case STRING -> stringValue;
      case NUMBER -> String.valueOf(numberValue);
      case BOOL -> String.valueOf(boolValue);
      default -> null;
    };
  }

  /// Returns this node's numeric payload; strings are parsed, booleans map to 0/1, and every
  /// other node type returns `0`.
  ///
  /// @return The numeric value of this node, or `0` for non-numeric types.
  public double asDouble() {
    return switch (kind) {
      case NUMBER -> numberValue;
      case STRING -> parseDoubleSafe(stringValue);
      case BOOL -> boolValue ? 1 : 0;
      default -> 0;
    };
  }

  /// Returns [#asDouble()] narrowed to a float.
  ///
  /// @return The numeric value of this node cast to `float`.
  public float asFloat() {
    return (float) asDouble();
  }

  /// Returns [#asDouble()] narrowed to an int.
  ///
  /// @return The numeric value of this node cast to `int`.
  public int asInt() {
    return (int) asDouble();
  }

  /// Returns this node's boolean payload; strings compare against `"true"` and numbers are
  /// `true` when nonzero.
  ///
  /// @return The boolean interpretation of this node's value.
  public boolean asBool() {
    return switch (kind) {
      case BOOL -> boolValue;
      case STRING -> "true".equalsIgnoreCase(stringValue);
      case NUMBER -> numberValue != 0;
      default -> false;
    };
  }

  /// Reads a named string field.
  ///
  /// @param childName The field name.
  /// @param defaultValue Returned when the field is absent or null.
  /// @return The field's string value or the default.
  public String getString(@NotNull String childName, @Nullable String defaultValue) {
    FlixelJsonValue child = get(childName);
    if (child == null || child.isNull()) {
      return defaultValue;
    }
    String s = child.asString();
    return s != null ? s : defaultValue;
  }

  /// Reads a named float field.
  ///
  /// @param childName The field name.
  /// @param defaultValue Returned when the field is absent.
  /// @return The field's float value or the default.
  public float getFloat(@NotNull String childName, float defaultValue) {
    FlixelJsonValue child = get(childName);
    return child != null && !child.isNull() ? child.asFloat() : defaultValue;
  }

  /// Reads a named int field.
  ///
  /// @param childName The field name.
  /// @param defaultValue Returned when the field is absent.
  /// @return The field's int value or the default.
  public int getInt(@NotNull String childName, int defaultValue) {
    FlixelJsonValue child = get(childName);
    return child != null && !child.isNull() ? child.asInt() : defaultValue;
  }

  /// Reads a named boolean field.
  ///
  /// @param childName The field name.
  /// @param defaultValue Returned when the field is absent.
  /// @return The field's boolean value or the default.
  public boolean getBool(@NotNull String childName, boolean defaultValue) {
    FlixelJsonValue child = get(childName);
    return child != null && !child.isNull() ? child.asBool() : defaultValue;
  }

  /// Iterates this node's children (empty for non-container nodes).
  ///
  /// Note that this allocates an iterator; hot paths should index with [#get(int)] and
  /// [#getSize()] instead.
  @NotNull
  @Override
  public Iterator<FlixelJsonValue> iterator() {
    if (children == null) {
      children = new FlixelArray<>(0);
    }
    return children.iterator();
  }

  private static double parseDoubleSafe(@Nullable String value) {
    if (value == null) {
      return 0;
    }
    try {
      return Double.parseDouble(value);
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  private static boolean matchesElement(
      @Nullable FlixelJsonValue current,
      @Nullable FlixelJsonValue target,
      boolean identity) {
    if (identity) {
      return current == target;
    }
    if (current == target) {
      return true;
    }
    if (current == null || target == null || current.kind != target.kind) {
      return false;
    }
    return switch (current.kind) {
      case STRING -> Objects.equals(current.stringValue, target.stringValue);
      case NUMBER -> Double.compare(current.numberValue, target.numberValue) == 0;
      case BOOL -> current.boolValue == target.boolValue;
      case NULL -> true;
      case OBJECT, ARRAY -> false;
    };
  }

  private void clearChildren() {
    if (children != null) {
      children.clear();
    } else {
      children = new FlixelArray<>(8);
    }
  }

  private void ensureArray() {
    if (!isArray()) {
      throw new IllegalStateException(
          "Cannot perform array operation on non-array node of type \"" + kind + "\"");
    }
  }

  private void ensureChildren() {
    if (children == null) {
      children = new FlixelArray<>(8);
    }
  }

  /// The JSON node kinds.
  public enum Kind {
    OBJECT,
    ARRAY,
    STRING,
    NUMBER,
    BOOL,
    NULL
  }
}
