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
package org.flixelgdx.gradle.project;

import java.util.function.BooleanSupplier;

/**
 * Something the computer needs before a platform's module can be included, such as the Android SDK.
 *
 * <p>A platform that is listed but misses a requirement is skipped with a warning instead of failing the build, so a
 * teammate without the Android SDK can still work on the desktop version.
 *
 * @param check Tells whether the requirement is met. It is only asked when a game lists the platform.
 * @param reason What is missing, worded to follow "but" in the warning, such as {@code no Android SDK was found}.
 * @param help Full sentences for the warning that say how to fix it.
 * @param passed What the {@code doctor} report says when the requirement is met.
 * @param failed What the {@code doctor} report says when it is not, with how to fix it.
 */
record PlatformRequirement(BooleanSupplier check, String reason, String help, String passed, String failed) {
}
