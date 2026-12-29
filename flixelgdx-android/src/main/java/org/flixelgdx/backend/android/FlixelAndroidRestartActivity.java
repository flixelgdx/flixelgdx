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
package org.flixelgdx.backend.android;

import org.jetbrains.annotations.NotNull;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Process;
import androidx.core.content.IntentCompat;

/**
 * An invisible activity that opens the game again in a fresh process.
 *
 * <p>Android keeps the process of a closed game around, and may create the game's activity a second time inside it.
 * FlixelGDX and most games keep their state in static fields, which still hold what the first run left behind, so
 * starting twice in one process is not possible. Think of a board game: instead of trying to put every piece back
 * where it belongs, this opens a new box.
 *
 * <p>The activity is declared with its own process in this library's manifest, because the old one has to end before
 * the game opens again. Games do not register or start it themselves; {@link FlixelAndroidLauncher} does.
 */
public class FlixelAndroidRestartActivity extends Activity {

  /** Intent extra holding the intent that opened the game. */
  private static final String EXTRA_GAME = "org.flixelgdx.RESTART_GAME";

  /** Intent extra holding the id of the process to end first. */
  private static final String EXTRA_PROCESS = "org.flixelgdx.RESTART_PROCESS";

  /**
   * Ends this process and opens the given activity again in a new one, with the same intent.
   *
   * @param activity The game's activity.
   */
  static void restart(@NotNull Activity activity) {
    Intent intent = new Intent(activity, FlixelAndroidRestartActivity.class);
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    intent.putExtra(EXTRA_GAME, new Intent(activity.getIntent()).setClass(activity, activity.getClass()));
    intent.putExtra(EXTRA_PROCESS, Process.myPid());
    activity.startActivity(intent);
    // Leave right away, so the rest of the activity's onCreate(...) cannot touch the old game.
    Runtime.getRuntime().exit(0);
  }

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    // The old process normally ended itself already. This makes sure of it.
    Process.killProcess(getIntent().getIntExtra(EXTRA_PROCESS, -1));
    Intent game = IntentCompat.getParcelableExtra(getIntent(), EXTRA_GAME, Intent.class);
    if (game != null) {
      startActivity(game.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }
    finish();
    Runtime.getRuntime().exit(0);
  }
}
