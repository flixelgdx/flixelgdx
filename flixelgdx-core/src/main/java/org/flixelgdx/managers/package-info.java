/**
 * The manager system, which lets any object follow the game's global lifecycle from creation to
 * destruction.
 *
 * <p>Think of the game loop as a subway line. The train always stops at the same stations in the
 * same order (create, update, draw, resize, state switch, destroy), and anyone can board it and
 * ride along. A manager is a passenger: it tells the train which stations it cares about, and the
 * framework calls it at each one. It never has to subclass
 * {@link org.flixelgdx.FlixelGame FlixelGame} or patch the loop itself.
 *
 * <p>The package has two types:
 *
 * <ul>
 *   <li>{@link org.flixelgdx.managers.FlixelManager FlixelManager}, the interface a manager
 *       implements. Every hook has an empty default, so a manager only overrides the ones it
 *       needs.</li>
 *   <li>{@link org.flixelgdx.managers.FlixelManagers FlixelManagers}, the registry that holds every
 *       manager and calls its hooks in order. The game owns one, reached through
 *       {@link org.flixelgdx.Flixel#managers Flixel.managers}.</li>
 * </ul>
 *
 * <p>The framework's own systems are managers too: the assets, the renderer, the cameras, the
 * global overlay, every input device, the debugger, the global tweens and timers, and the sound.
 * Your managers run through the exact same lifecycle as they do.
 *
 * <h2>Writing a manager</h2>
 * <p>Implement {@link org.flixelgdx.managers.FlixelManager FlixelManager} and override only the
 * hooks you need. For example, a manager that counts how long the game has been running:
 *
 * <pre>{@code
 * public class PlayTimeManager implements FlixelManager {
 *
 *   private float seconds;
 *
 *   @Override
 *   public void update(float elapsed) {
 *     seconds += elapsed; // Runs every frame, right before the state updates.
 *   }
 *
 *   @NotNull
 *   @Override
 *   public String getName() {
 *     return "mygame.playtime"; // Shows up as this manager's section in the profiler.
 *   }
 *
 *   public float getSeconds() {
 *     return seconds;
 *   }
 * }
 * }</pre>
 *
 * <h2>Registering a manager</h2>
 * <p>Add the manager with
 * {@link org.flixelgdx.managers.FlixelManagers#add(FlixelManager) FlixelManagers.add(...)}. The
 * best place to do it is a boot callback, so the manager is created along with the rest of the
 * game:
 *
 * <pre>{@code
 * Flixel.boot.afterStart(() -> Flixel.managers.add(new PlayTimeManager()));
 * }</pre>
 *
 * <p>A manager added while the game is already running is created right away, and a manager
 * removed with {@link org.flixelgdx.managers.FlixelManagers#remove(FlixelManager)
 * FlixelManagers.remove(...)} while the game is running is destroyed right away. Adding or removing
 * a manager from inside another manager's hook is safe, and never makes the registry skip or repeat
 * any other manager.
 *
 * <p>If the manager lives in a field that can be swapped out later, register a source instead with
 * {@link org.flixelgdx.managers.FlixelManagers#add(java.util.function.Supplier, int)
 * FlixelManagers.add(source, order)}. The registry looks the manager up from the source every time
 * a hook runs, so swapping the field never leaves a stale manager behind:
 *
 * <pre>{@code
 * Flixel.managers.add(() -> MyLibrary.instance, FlixelManager.ORDER_DEFAULT);
 * }</pre>
 *
 * <h2>Choosing an order</h2>
 * <p>Every manager has an {@linkplain org.flixelgdx.managers.FlixelManager#getOrder() order}.
 * Each hook visits the managers from the lowest order to the highest, and managers with the same
 * order run in the order they were added. Destruction is the one exception: it runs from the
 * highest order to the lowest, so a manager is always destroyed before the managers it depends on.
 *
 * <p>The built-in managers use the {@code ORDER_*} constants of
 * {@link org.flixelgdx.managers.FlixelManager FlixelManager}, which are spaced apart so your
 * manager can slip in between two of them. The default,
 * {@link org.flixelgdx.managers.FlixelManager#ORDER_DEFAULT ORDER_DEFAULT}, runs after every
 * built-in manager, so it already sees this frame's input, tweens, and timers. To see this frame's
 * input before the debugger takes the input it owns, pick an order between the input actions and
 * the debugger:
 *
 * <pre>{@code
 * @Override
 * public int getOrder() {
 *   return FlixelManager.ORDER_ACTIONS + 50;
 * }
 * }</pre>
 *
 * <p>The order is read once, when the manager is added, so changing what {@code getOrder()}
 * returns later has no effect.
 *
 * <h2>Hooks in one frame</h2>
 * <p>One frame calls the hooks in this order:
 *
 * <ol>
 *   <li>{@code beginFrame()}, before anything is updated or drawn.</li>
 *   <li>{@code preUpdate(elapsed)}, {@code update(elapsed)}, then the state updates, then
 *       {@code postUpdate(elapsed)}.</li>
 *   <li>{@code preDraw(batch)}, then {@code draw(batch)}. During the draw pass the renderer draws
 *       every camera and calls {@code drawCamera(camera, batch)} once per camera, after the state
 *       drew on it.</li>
 *   <li>{@code postDraw(batch)}, after the frame is drawn.</li>
 *   <li>{@code endFrame()}, after the frame is updated and drawn.</li>
 * </ol>
 *
 * <p>The other hooks run when their event happens: {@code create()}, {@code resize(...)}, the
 * focus hooks, {@code onSuspended()}, {@code onPaused(...)}, the three state switch hooks, and
 * {@code destroy()}. See {@link org.flixelgdx.managers.FlixelManager FlixelManager} for what each
 * one receives.
 *
 * <h2>Pausing</h2>
 * <p>While the game is paused (by the debugger, or by {@link org.flixelgdx.Flixel#autoPause
 * Flixel.autoPause} when the window loses focus), the three update hooks are skipped for every
 * manager whose {@link org.flixelgdx.managers.FlixelManager#isPausable() isPausable()} returns
 * {@code true}, which is the default. Return {@code false} for work that must keep running while
 * paused, such as reading input. The draw hooks and the event hooks always run.
 *
 * <h2>Drawing from a manager</h2>
 * <p>A manager can draw in three places, depending on where the picture should end up:
 *
 * <ul>
 *   <li>In the world, inside each camera: override {@code drawCamera(camera, batch)}. The batch is
 *       already begun with the camera's projection.</li>
 *   <li>At fixed screen coordinates, like a HUD: add objects to
 *       {@link org.flixelgdx.Flixel#overlay Flixel.overlay} instead of drawing from a hook.</li>
 *   <li>On the finished window picture: override {@code draw(batch)} with an order after the
 *       renderer, or {@code postDraw(batch)}. The batch has not been begun.</li>
 * </ul>
 *
 * @see org.flixelgdx.managers.FlixelManager
 * @see org.flixelgdx.managers.FlixelManagers
 * @see org.flixelgdx.Flixel#managers
 */
package org.flixelgdx.managers;
