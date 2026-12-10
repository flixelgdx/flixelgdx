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
package org.flixelgdx.backend.desktop.runtime;

import org.flixelgdx.Flixel;
import org.flixelgdx.backend.FlixelLaunchArgs;
import org.flixelgdx.backend.FlixelRuntimeDevice;
import org.flixelgdx.backend.FlixelSingleInstance;
import org.flixelgdx.logging.FlixelLogger;
import org.flixelgdx.signal.FlixelSignal;
import org.jetbrains.annotations.NotNull;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.Channels;
import java.nio.channels.ClosedChannelException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Keeps one copy of a desktop game running, and forwards the launch arguments of any later copy to it.
 *
 * <p>The first copy locks a file in the system's temporary folder and listens on a local socket next to it. A later
 * copy fails to get the lock, so it connects to the socket, sends its launch arguments, and reports that another
 * copy is running. The first copy reads them on a background thread and fires {@link #getSignal()} on the main
 * thread. The lock is released by the operating system when the first copy exits, even if it crashes.
 *
 * <p>{@link FlixelDesktopRuntimeDevice} uses this to implement
 * {@link FlixelRuntimeDevice#requestSingleInstance(String)}.
 */
public class FlixelDesktopSingleInstance {

  /** How long a later copy waits between two attempts, in milliseconds. */
  private static final long CONNECT_DELAY_MILLIS = 100L;

  /** How many times a later copy tries to reach the first copy, which may still be starting up. */
  private static final int CONNECT_ATTEMPTS = 20;

  private static final FlixelLogger LOG = Flixel.log.tagged("Runtime/Desktop");

  private final FlixelSignal<FlixelLaunchArgs> signal = new FlixelSignal<>();
  private FileChannel lockChannel;
  private FileLock lock;
  private ServerSocketChannel server;

  private boolean requested;
  private boolean result;

  /**
   * Checks whether another copy of the game holds {@code id}, and takes it when none does.
   *
   * <p>When another copy holds it, {@code ownArgs} is sent to that copy and this returns {@code false}. When the
   * check itself fails (for example because the temporary folder cannot be written), a warning is logged and this
   * returns {@code true}, so the game still starts. Only the first call does any work; later calls return its
   * answer.
   *
   * @param id The game's single-instance ID.
   * @param ownArgs This copy's launch arguments, sent to the first copy when one is running.
   * @return {@code true} if this is the only running copy, {@code false} otherwise.
   * @throws NullPointerException If {@code id} or {@code ownArgs} is {@code null}.
   * @throws IllegalArgumentException If {@code id} is blank.
   */
  public boolean request(@NotNull String id, @NotNull FlixelLaunchArgs ownArgs) {
    FlixelSingleInstance.checkId(id);
    if (requested) {
      return result;
    }
    requested = true;
    Path dir = Path.of(System.getProperty("java.io.tmpdir"), "flixelgdx-" + FlixelSingleInstance.toFileName(id));
    Path socket = dir.resolve("instance.sock");
    try {
      Files.createDirectories(dir);
      FileChannel channel = FileChannel.open(dir.resolve("instance.lock"), StandardOpenOption.CREATE,
          StandardOpenOption.WRITE);
      FileLock acquired = channel.tryLock();
      if (acquired == null) {
        channel.close();
        forward(socket, FlixelSingleInstance.toArgs(ownArgs));
        result = false;
        return false;
      }
      lockChannel = channel;
      lock = acquired;
      Files.deleteIfExists(socket);
      server = ServerSocketChannel.open(StandardProtocolFamily.UNIX);
      server.bind(UnixDomainSocketAddress.of(socket));
      Thread listener = new Thread(this::listen, "flixel-single-instance");
      listener.setDaemon(true);
      listener.start();
    } catch (IOException | OverlappingFileLockException | UnsupportedOperationException e) {
      LOG.warn("Could not check for another running copy of the game, so this copy keeps running.", e);
    }
    result = true;
    return true;
  }

  private void listen() {
    while (true) {
      try (SocketChannel client = server.accept()) {
        receive(client);
      } catch (ClosedChannelException e) {
        return;
      } catch (IOException e) {
        LOG.warn("Could not read the launch arguments of another copy of the game.", e);
      }
    }
  }

  private void receive(SocketChannel client) throws IOException {
    DataInputStream in = new DataInputStream(Channels.newInputStream(client));
    int count = in.readInt();
    if (count < 0 || count > 4096) {
      return;
    }
    String[] args = new String[count];
    for (int i = 0; i < count; i++) {
      args[i] = in.readUTF();
    }
    FlixelLaunchArgs parsed = FlixelLaunchArgs.parse(args);
    Flixel.runtime.queueMainThread(() -> signal.dispatch(parsed));
  }

  private static void forward(Path socket, String[] args) {
    for (int attempt = 0; attempt < CONNECT_ATTEMPTS; attempt++) {
      if (trySend(socket, args)) {
        return;
      }
      // The first copy may still be starting and not listening yet; wait a moment and try again.
      try {
        Thread.sleep(CONNECT_DELAY_MILLIS);
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
        return;
      }
    }
    LOG.warn("Another copy of the game is running, but its launch arguments could not be sent to it.");
  }

  private static boolean trySend(Path socket, String[] args) {
    try (SocketChannel channel = SocketChannel.open(UnixDomainSocketAddress.of(socket))) {
      DataOutputStream out = new DataOutputStream(Channels.newOutputStream(channel));
      out.writeInt(args.length);
      for (String arg : args) {
        out.writeUTF(arg);
      }
      out.flush();
      return true;
    } catch (IOException e) {
      return false;
    }
  }

  /**
   * Returns the signal fired, on the main thread, with the launch arguments of each later copy of the game.
   *
   * @return The signal; never {@code null}.
   */
  @NotNull
  public FlixelSignal<FlixelLaunchArgs> getSignal() {
    return signal;
  }
}
