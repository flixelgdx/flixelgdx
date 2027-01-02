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
package org.flixelgdx.backend.gpu;

import org.flixelgdx.Flixel;
import org.flixelgdx.backend.gpu.wgsl.FlixelWgsl;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.collections.FlixelList;
import org.flixelgdx.collections.FlixelLongMap;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.graphics.FlixelBatch;
import org.flixelgdx.graphics.FlixelBlendMode;
import org.flixelgdx.graphics.FlixelDisplayMode;
import org.flixelgdx.graphics.FlixelGlobalShaderPipeline;
import org.flixelgdx.graphics.FlixelGraphicsApi;
import org.flixelgdx.graphics.FlixelGraphicsManager;
import org.flixelgdx.graphics.FlixelImage;
import org.flixelgdx.graphics.FlixelPixelReadback;
import org.flixelgdx.graphics.FlixelRenderStats;
import org.flixelgdx.graphics.FlixelRenderTarget;
import org.flixelgdx.graphics.FlixelShader;
import org.flixelgdx.graphics.FlixelShaderProgram;
import org.flixelgdx.graphics.FlixelTexture;
import org.flixelgdx.graphics.FlixelUnsupportedShader;
import org.flixelgdx.logging.FlixelLogger;
import org.flixelgdx.math.FlixelMath;
import org.flixelgdx.math.FlixelMatrix;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import io.github.stringdotjar.jwebgpu.GpuAdapter;
import io.github.stringdotjar.jwebgpu.GpuAdapterInfo;
import io.github.stringdotjar.jwebgpu.GpuBackendType;
import io.github.stringdotjar.jwebgpu.GpuBindGroup;
import io.github.stringdotjar.jwebgpu.GpuBuffer;
import io.github.stringdotjar.jwebgpu.GpuBufferDescriptor;
import io.github.stringdotjar.jwebgpu.GpuBufferUsage;
import io.github.stringdotjar.jwebgpu.GpuCallbackMode;
import io.github.stringdotjar.jwebgpu.GpuCommandBuffer;
import io.github.stringdotjar.jwebgpu.GpuCommandEncoder;
import io.github.stringdotjar.jwebgpu.GpuCompositeAlphaMode;
import io.github.stringdotjar.jwebgpu.GpuDevice;
import io.github.stringdotjar.jwebgpu.GpuExtent3D;
import io.github.stringdotjar.jwebgpu.GpuFeatureName;
import io.github.stringdotjar.jwebgpu.GpuIndexFormat;
import io.github.stringdotjar.jwebgpu.GpuLimits;
import io.github.stringdotjar.jwebgpu.GpuLoadOp;
import io.github.stringdotjar.jwebgpu.GpuMapAsyncStatus;
import io.github.stringdotjar.jwebgpu.GpuMapMode;
import io.github.stringdotjar.jwebgpu.GpuPresentMode;
import io.github.stringdotjar.jwebgpu.GpuQueue;
import io.github.stringdotjar.jwebgpu.GpuRenderPassColorAttachment;
import io.github.stringdotjar.jwebgpu.GpuRenderPassDescriptor;
import io.github.stringdotjar.jwebgpu.GpuRenderPassEncoder;
import io.github.stringdotjar.jwebgpu.GpuRenderPipeline;
import io.github.stringdotjar.jwebgpu.GpuStatus;
import io.github.stringdotjar.jwebgpu.GpuStoreOp;
import io.github.stringdotjar.jwebgpu.GpuSurface;
import io.github.stringdotjar.jwebgpu.GpuSurfaceCapabilities;
import io.github.stringdotjar.jwebgpu.GpuSurfaceConfiguration;
import io.github.stringdotjar.jwebgpu.GpuSurfaceGetCurrentTextureStatus;
import io.github.stringdotjar.jwebgpu.GpuSurfaceTexture;
import io.github.stringdotjar.jwebgpu.GpuTexelCopyBufferInfo;
import io.github.stringdotjar.jwebgpu.GpuTexelCopyBufferLayout;
import io.github.stringdotjar.jwebgpu.GpuTexelCopyTextureInfo;
import io.github.stringdotjar.jwebgpu.GpuTexture;
import io.github.stringdotjar.jwebgpu.GpuTextureAspect;
import io.github.stringdotjar.jwebgpu.GpuTextureDescriptor;
import io.github.stringdotjar.jwebgpu.GpuTextureDimension;
import io.github.stringdotjar.jwebgpu.GpuTextureFormat;
import io.github.stringdotjar.jwebgpu.GpuTextureUsage;
import io.github.stringdotjar.jwebgpu.GpuTextureView;

import java.nio.ByteBuffer;
import java.util.Objects;

/**
 * The one WebGPU renderer that every platform shares.
 *
 * <p>This class implements {@link FlixelGraphicsManager} on top of {@code jwebgpu-api} only. The platform
 * (desktop, Android, web) supplies the pieces that differ: it installs a jwebgpu backend, creates a
 * {@code GpuSurface} for its window, runs a {@link FlixelGpuBootstrap}, and then hands the finished device to
 * {@link #initialize}. From then on a frame is {@link #beginFrame()}, drawing through {@link #getBatch()}, and
 * {@link #endFrame()}.
 *
 * <h2>How a frame is recorded</h2>
 *
 * <p>The whole frame goes into one command encoder. Nothing reaches the GPU until {@link #endFrame()} submits it,
 * but {@code queue.writeBuffer(...)} takes effect <em>before</em> the commands submitted after it. So every draw
 * copies its vertices and uniforms to its own slice of a ring buffer and binds that slice with an offset, instead
 * of reusing one spot. When a ring fills up the renderer submits the commands recorded so far, rewinds the rings
 * and carries on; the queue keeps the order straight.
 *
 * <p>The old API drew into numbered "views". Here the equivalent is a stack of <em>levels</em>: level 0 is the
 * screen (or the scaled scene surface) and every {@link FlixelRenderTarget#begin()} pushes a level. A level
 * remembers whether it still needs clearing, and a render pass is opened lazily on the first draw using a clear
 * or load operation accordingly. That is how {@link #clear(float, float, float, float)} works: it never issues a
 * clear command, it only changes how the next pass begins.
 *
 * <h2>Coordinates</h2>
 *
 * <p>Everything is top-left origin with Y pointing down, in pixels. Render targets are stored top-down too, so
 * they are never flipped. Clip-space depth runs from 0 to 1 ({@link #isDepthZeroToOne()} is {@code true}).
 */
public class FlixelGpuGraphics implements FlixelGraphicsManager {

  private static final long VERTEX_RING_BYTES = 4L << 20;
  private static final long UNIFORM_RING_BYTES = 1L << 20;

  /** The largest staging buffer a texture readback may use, which is 128 MB. */
  private static final long MAX_READBACK_BYTES = 128L << 20;
  private static final FlixelLogger LOG = Flixel.log.tagged("Graphics");

  // The built-in sprite shader. The preamble from FlixelWgsl is put in front of it like any other shader.
  private static final String SPRITE_SHADER = """
      // The built-in sprite shader: the texel times the vertex tint. Premultiplication is left to the blend mode.

      @fragment
      fn fs_main(in: FlixelVertexOutput) -> @location(0) vec4f {
        return textureSample(flixelTexture, flixelSampler, in.uv) * in.color;
      }
      """;

  /** WebGPU requires the rows of a texture-to-buffer copy to start at multiples of this many bytes. */
  private static final int READBACK_ROW_ALIGNMENT = 256;
  private static final int MAX_LEVELS = 16;
  private static final int SPARE = MAX_LEVELS;
  private static final int GLOBALS_FLOATS = FlixelWgsl.GLOBALS_SIZE / 4;

  /** The smoothing factor of the frame rate average. */
  public double smoothingFactor = 0.1;

  private long lastFrameNanos = System.nanoTime();
  private long frameStartNanos;
  private long ringEpoch;
  private long nextTextureId = 1L;
  private double averageFps;

  private final Object gpuLock = new Object();
  private final FlixelStatsLog statsLog = new FlixelStatsLog();
  private final FlixelGpuBatch batch = new FlixelGpuBatch(this);
  private final FlixelArray<FlixelDisplayMode> displayModes = new FlixelArray<>();
  private final FlixelGlobalShaderPipeline pipeline = new FlixelGlobalShaderPipeline();
  private final FlixelLongMap<FlixelGpuTexture> textures = new FlixelLongMap<>();
  private final FlixelRenderStats stats = new FlixelRenderStats();
  private final FlixelMatrix combined = new FlixelMatrix();
  private final FlixelMatrix compositeOrtho = new FlixelMatrix();
  private final FlixelMatrix identity = new FlixelMatrix();
  private final float[] globals = new float[GLOBALS_FLOATS];
  private final float[] opaqueVertices = new float[FlixelGpuBatch.floatsPerQuad()];
  private final int[] dynamicOffset = new int[1];
  private final GpuCommandBuffer[] submitArray = new GpuCommandBuffer[1];

  private final GpuRenderPassDescriptor passDescriptor = new GpuRenderPassDescriptor(1);
  private final GpuSurfaceTexture surfaceTexture = new GpuSurfaceTexture();
  private final GpuSurfaceConfiguration surfaceConfig = new GpuSurfaceConfiguration();
  private final GpuSurfaceCapabilities capabilities = new GpuSurfaceCapabilities(16, 8, 8);
  private final GpuTextureDescriptor textureDescriptor = new GpuTextureDescriptor();
  private final GpuTexelCopyTextureInfo copyDestination = new GpuTexelCopyTextureInfo();
  private final GpuTexelCopyBufferLayout copyLayout = new GpuTexelCopyBufferLayout();
  private final GpuExtent3D copyExtent = new GpuExtent3D();
  private final GpuAdapterInfo adapterInfo = new GpuAdapterInfo();
  private final GpuLimits limits = new GpuLimits();

  private final GpuTextureView[] levelView = new GpuTextureView[MAX_LEVELS + 1];
  private final GpuTextureFormat[] levelFormat = new GpuTextureFormat[MAX_LEVELS + 1];
  private final FlixelGpuRenderTarget[] levelTarget = new FlixelGpuRenderTarget[MAX_LEVELS + 1];
  private final int[] levelWidth = new int[MAX_LEVELS + 1];
  private final int[] levelHeight = new int[MAX_LEVELS + 1];
  private final int[] viewX = new int[MAX_LEVELS + 1];
  private final int[] viewY = new int[MAX_LEVELS + 1];
  private final int[] viewW = new int[MAX_LEVELS + 1];
  private final int[] viewH = new int[MAX_LEVELS + 1];
  private final int[] cutX = new int[MAX_LEVELS + 1];
  private final int[] cutY = new int[MAX_LEVELS + 1];
  private final int[] cutW = new int[MAX_LEVELS + 1];
  private final int[] cutH = new int[MAX_LEVELS + 1];
  private final float[] clearColor = new float[(MAX_LEVELS + 1) * 4];
  private final boolean[] clearPending = new boolean[MAX_LEVELS + 1];
  private final boolean[] cutEnabled = new boolean[MAX_LEVELS + 1];

  private FlixelGraphicsApi api = FlixelGraphicsApi.WEBGPU;
  private FlixelGraphicsApi requestedApi = FlixelGraphicsApi.WEBGPU;
  private GpuTextureFormat surfaceFormat = GpuTextureFormat.RGBA8_UNORM;

  private GpuAdapter adapter;
  private GpuDevice device;
  private GpuQueue queue;
  private GpuSurface surface;
  private GpuCommandEncoder encoder;
  private GpuRenderPassEncoder pass;
  private GpuCommandBuffer commands;
  private GpuTexture headlessTexture;
  private GpuTextureView headlessView;
  private GpuTextureView surfaceView;
  private GpuBuffer quadIndices;
  private FlixelGpuRing vertexRing;
  private FlixelGpuRing uniformRing;
  private FlixelGpuPipelines pipelines;
  private FlixelGpuShaderProgram spriteProgram;
  private FlixelGpuTexture opaqueTexture;
  private FlixelGpuRenderTarget sceneTarget;

  /** The reusable copy of the latest readback. It is only valid during the callback that receives it. */
  @Nullable
  private ByteBuffer readbackCopy;

  /** The caller waiting for the next finished frame, or {@code null}. See {@link #captureScene}. */
  @Nullable
  private FlixelPixelReadback pendingCapture;
  private FlixelImageDecoder decoder;
  private volatile FlixelBasisTranscoder basisTranscoder;
  private Runnable eventPump;
  private GpuRenderPipeline lastPipeline;

  private int deviceEpoch;
  private int pendingReadbacks;
  private int uniformAlignment = 256;
  private int backBufferWidth;
  private int backBufferHeight;
  private int renderWidth;
  private int renderHeight;
  private int sceneWidth;
  private int sceneHeight;
  private int depth;
  private int passLevel;
  private float renderScale = 1f;
  private float compositeScale = 1f;
  private float compositeOffsetX;
  private float compositeOffsetY;

  private volatile int targetFps;
  private volatile int blockFormats = FlixelGpuBlockFormat.RGBA8.bit();

  private boolean transparentFramebuffer;
  private boolean vsync = true;
  private boolean surfaceDirty;
  private boolean surfaceDetached;
  private boolean frameActive;
  private boolean passOpen;
  private boolean externalPass;
  private boolean stateDirty;
  private boolean renderResolutionEnabled;
  private boolean windowedRenderResolution;
  private boolean renderSmooth = true;
  private boolean sceneActive;
  private boolean sceneDrawn;
  private boolean sceneTargetDirty;
  private boolean statsEnabled;
  private boolean ringWarned;

  /** Creates a renderer. Call {@link #initialize} before the first frame. */
  public FlixelGpuGraphics() {
    String value = System.getProperty("flixel.render.stats", "").trim().toLowerCase();
    statsEnabled = value.equals("true") || value.equals("log");
  }

  /**
   * Builds every GPU resource the renderer needs, once the platform has a device.
   *
   * @param adapter The adapter the device came from.
   * @param device The device to render with.
   * @param surface The surface to present to, or {@code null} to render off-screen into a texture (for tests
   *     and tools).
   * @param width The initial back buffer width in pixels.
   * @param height The initial back buffer height in pixels.
   * @param transparent Whether the window's alpha channel should reach the desktop compositor.
   * @param decoder How to decode encoded image files, or {@code null} when the platform loads pixels itself.
   */
  public void initialize(@NotNull GpuAdapter adapter, @NotNull GpuDevice device, @Nullable GpuSurface surface,
      int width, int height, boolean transparent, @Nullable FlixelImageDecoder decoder) {
    this.adapter = adapter;
    this.device = device;
    this.surface = surface;
    this.surfaceDetached = false;
    this.deviceEpoch++;
    this.decoder = decoder;
    this.transparentFramebuffer = transparent;
    this.backBufferWidth = Math.max(1, width);
    this.backBufferHeight = Math.max(1, height);
    this.queue = device.getQueue();

    adapter.getInfo(adapterInfo);
    api = apiOf(adapterInfo);
    if (device.getLimits(limits) != null && limits.minUniformBufferOffsetAlignment > 0) {
      uniformAlignment = Math.max(limits.minUniformBufferOffsetAlignment, 16);
    }
    blockFormats = queryBlockFormats(device);

    pipelines = new FlixelGpuPipelines(device);
    vertexRing = new FlixelGpuRing(device, GpuBufferUsage.VERTEX, VERTEX_RING_BYTES, "flixel vertices");
    uniformRing = new FlixelGpuRing(device, GpuBufferUsage.UNIFORM, UNIFORM_RING_BYTES, "flixel uniforms");
    quadIndices = createQuadIndexBuffer();

    spriteProgram = pipelines.createSpriteProgram(SPRITE_SHADER, this);
    opaqueTexture = createOpaqueTexture();
    configureSurface();
    surfaceDirty = false;
  }

  private static int queryBlockFormats(GpuDevice device) {
    int mask = 0;
    FlixelGpuBlockFormat[] all = FlixelGpuBlockFormat.values();
    for (FlixelGpuBlockFormat flixelGpuBlockFormat : all) {
      GpuFeatureName feature = flixelGpuBlockFormat.getFeature();
      if (feature == null || device.hasFeature(feature)) {
        mask |= flixelGpuBlockFormat.bit();
      }
    }
    return mask;
  }

  private GpuBuffer createQuadIndexBuffer() {
    int quads = FlixelGpuBatch.maxQuads();
    short[] indices = new short[quads * FlixelGpuBatch.indicesPerQuad()];
    for (int q = 0; q < quads; q++) {
      int v = q * FlixelGpuBatch.verticesPerQuad();
      int i = q * FlixelGpuBatch.indicesPerQuad();
      indices[i] = (short) v;
      indices[i + 1] = (short) (v + 1);
      indices[i + 2] = (short) (v + 2);
      indices[i + 3] = (short) (v + 2);
      indices[i + 4] = (short) (v + 3);
      indices[i + 5] = (short) v;
    }
    GpuBufferDescriptor d = new GpuBufferDescriptor();
    d.label = "flixel quad indices";
    d.usage = GpuBufferUsage.INDEX | GpuBufferUsage.COPY_DST;
    d.size = (long) indices.length * 2L;
    GpuBuffer buffer = device.createBuffer(d);
    queue.writeBuffer(buffer, 0L, indices, 0, indices.length);
    return buffer;
  }

  private FlixelGpuTexture createOpaqueTexture() {
    FlixelImage pixel = new FlixelImage(1, 1);
    pixel.fill(0xFFFFFFFF);
    return new FlixelGpuTexture(this, pixel);
  }

  private static FlixelGraphicsApi apiOf(GpuAdapterInfo info) {
    if (info.backendType == null) {
      return FlixelGraphicsApi.WEBGPU;
    }
    return switch (info.backendType) {
      case D3D11 -> FlixelGraphicsApi.DIRECT3D11;
      case D3D12 -> FlixelGraphicsApi.DIRECT3D12;
      case METAL -> FlixelGraphicsApi.METAL;
      case VULKAN -> FlixelGraphicsApi.VULKAN;
      case OPENGL -> FlixelGraphicsApi.OPENGL;
      case OPENGLES -> FlixelGraphicsApi.OPENGL_ES;
      default -> FlixelGraphicsApi.WEBGPU;
    };
  }

  /**
   * Converts a graphics API into the native backend type WebGPU is asked for when the device is created.
   *
   * <p>{@code null} and {@link FlixelGraphicsApi#WEBGPU} mean the automatic choice and give {@code UNDEFINED}.
   * {@link FlixelGraphicsApi#NOOP} gives the null backend, which draws nothing. An API WebGPU has no backend for
   * (such as a custom one made with {@link FlixelGraphicsApi#of(String)}) also gives {@code UNDEFINED}.
   *
   * @param api The graphics API, or {@code null}.
   * @return The matching backend type, or {@code UNDEFINED} for the automatic choice.
   */
  @NotNull
  public static GpuBackendType backendTypeOf(@Nullable FlixelGraphicsApi api) {
    if (api == null || api == FlixelGraphicsApi.WEBGPU) {
      return GpuBackendType.UNDEFINED;
    }
    if (api == FlixelGraphicsApi.VULKAN) {
      return GpuBackendType.VULKAN;
    }
    if (api == FlixelGraphicsApi.METAL) {
      return GpuBackendType.METAL;
    }
    if (api == FlixelGraphicsApi.DIRECT3D11) {
      return GpuBackendType.D3D11;
    }
    if (api == FlixelGraphicsApi.DIRECT3D12) {
      return GpuBackendType.D3D12;
    }
    if (api == FlixelGraphicsApi.OPENGL) {
      return GpuBackendType.OPENGL;
    }
    if (api == FlixelGraphicsApi.OPENGL_ES) {
      return GpuBackendType.OPENGLES;
    }
    if (api == FlixelGraphicsApi.NOOP) {
      return GpuBackendType.NULL;
    }
    return GpuBackendType.UNDEFINED;
  }

  /**
   * Returns the native backend type for the API requested with {@link #setApi(FlixelGraphicsApi)}, which the
   * platform runner passes to {@link FlixelGpuBootstrap#setBackendType(GpuBackendType)}.
   *
   * <p>A requested API WebGPU has no backend for is reported with a warning and gives {@code UNDEFINED}, so the
   * automatic choice is used instead. The request is kept after the graphics context exists, so a device that is
   * rebuilt (such as after an Android device loss) asks for the same API again.
   *
   * @return The backend type to request, or {@code UNDEFINED} for the automatic choice.
   */
  @NotNull
  public GpuBackendType getForcedBackendType() {
    GpuBackendType type = backendTypeOf(requestedApi);
    if (type == GpuBackendType.UNDEFINED && requestedApi != FlixelGraphicsApi.WEBGPU) {
      LOG.warn("The graphics API '{}' cannot be forced on this platform; letting WebGPU pick one.", requestedApi);
    }
    return type;
  }

  private void configureSurface() {
    if (surface == null) {
      surfaceFormat = GpuTextureFormat.RGBA8_UNORM;
      if (headlessView != null) {
        headlessView.release();
        headlessTexture.release();
      }
      headlessTexture = createRawTexture(backBufferWidth, backBufferHeight, GpuTextureFormat.RGBA8_UNORM, 1,
          GpuTextureUsage.RENDER_ATTACHMENT | GpuTextureUsage.COPY_SRC);
      headlessView = headlessTexture.createView(null);
      return;
    }
    capabilities.reset();
    surface.getCapabilities(adapter, capabilities);
    surfaceFormat = chooseFormat();
    surfaceConfig.reset();
    surfaceConfig.device = device;
    surfaceConfig.format = surfaceFormat;
    surfaceConfig.usage = GpuTextureUsage.RENDER_ATTACHMENT;
    surfaceConfig.width = backBufferWidth;
    surfaceConfig.height = backBufferHeight;
    surfaceConfig.alphaMode = chooseAlphaMode();
    surfaceConfig.presentMode = choosePresentMode();
    surface.configure(surfaceConfig);
  }

  private GpuTextureFormat chooseFormat() {
    GpuTextureFormat fallback = null;
    for (int i = 0; i < capabilities.formatCount; i++) {
      GpuTextureFormat f = capabilities.formats[i];
      if (f == GpuTextureFormat.BGRA8_UNORM || f == GpuTextureFormat.RGBA8_UNORM) {
        return f;
      }
      if (fallback == null) {
        fallback = f;
      }
    }
    return fallback != null ? fallback : GpuTextureFormat.BGRA8_UNORM;
  }

  private GpuCompositeAlphaMode chooseAlphaMode() {
    boolean unpremultiplied = false;
    boolean premultiplied = false;
    boolean opaque = false;
    for (int i = 0; i < capabilities.alphaModeCount; i++) {
      GpuCompositeAlphaMode m = capabilities.alphaModes[i];
      unpremultiplied |= m == GpuCompositeAlphaMode.UNPREMULTIPLIED;
      premultiplied |= m == GpuCompositeAlphaMode.PREMULTIPLIED;
      opaque |= m == GpuCompositeAlphaMode.OPAQUE;
    }
    if (transparentFramebuffer) {
      if (unpremultiplied) {
        return GpuCompositeAlphaMode.UNPREMULTIPLIED;
      }
      if (premultiplied) {
        return GpuCompositeAlphaMode.PREMULTIPLIED;
      }
    }
    return opaque ? GpuCompositeAlphaMode.OPAQUE : GpuCompositeAlphaMode.AUTO;
  }

  private GpuPresentMode choosePresentMode() {
    boolean immediate = false;
    boolean mailbox = false;
    for (int i = 0; i < capabilities.presentModeCount; i++) {
      GpuPresentMode m = capabilities.presentModes[i];
      immediate |= m == GpuPresentMode.IMMEDIATE;
      mailbox |= m == GpuPresentMode.MAILBOX;
    }
    if (vsync) {
      return GpuPresentMode.FIFO;
    }
    if (immediate) {
      return GpuPresentMode.IMMEDIATE;
    }
    return mailbox ? GpuPresentMode.MAILBOX : GpuPresentMode.FIFO;
  }

  /**
   * Tells the renderer the window changed size. The surface is reconfigured at the start of the next frame.
   *
   * @param width The new back buffer width in pixels.
   * @param height The new back buffer height in pixels.
   */
  public void onResize(int width, int height) {
    backBufferWidth = Math.max(1, width);
    backBufferHeight = Math.max(1, height);
    surfaceDirty = true;
  }

  /**
   * Stops presenting to the current surface without touching the device or any GPU resource.
   *
   * <p>A platform whose window can disappear while the app keeps running (Android destroys the surface of an app
   * that goes to the background) calls this <em>before</em> it releases the surface. Until
   * {@link #attachSurface} is called, {@link #beginFrame()} starts no frame and {@link #isFrameActive()} stays
   * {@code false}, so nothing is drawn. Textures, shaders and render targets stay valid, because they belong to the
   * device and not to the surface.
   *
   * <p>The caller still owns the {@link GpuSurface} and must release it itself; this method only unconfigures it.
   * Do not call it while a frame is being recorded.
   */
  public void detachSurface() {
    if (surface == null) {
      return;
    }
    frameActive = false;
    passOpen = false;
    externalPass = false;
    if (surfaceView != null) {
      surfaceView.release();
      surfaceView = null;
    }
    surface.unconfigure();
    surface = null;
    surfaceDetached = true;
  }

  /**
   * Starts presenting to a new surface after {@link #detachSurface()}, keeping every other resource.
   *
   * <p>The surface is configured right away with the given size, using the formats and present mode that the
   * surface supports. The caller keeps ownership of the surface and releases it after calling
   * {@link #detachSurface()} again.
   *
   * @param newSurface The surface to present to.
   * @param width The back buffer width in pixels.
   * @param height The back buffer height in pixels.
   */
  public void attachSurface(@NotNull GpuSurface newSurface, int width, int height) {
    surface = newSurface;
    surfaceDetached = false;
    backBufferWidth = Math.max(1, width);
    backBufferHeight = Math.max(1, height);
    configureSurface();
    surfaceDirty = false;
  }

  @NotNull
  @Override
  public FlixelGraphicsApi getApi() {
    return api;
  }

  /**
   * {@inheritDoc}
   *
   * <p>Until {@link #initialize} runs, {@link #getApi()} reports the requested API. The graphics context is created
   * once, so this is ignored with a warning after {@link #initialize} has run.
   *
   * @throws NullPointerException If {@code api} is {@code null}.
   */
  @Override
  public void setApi(@NotNull FlixelGraphicsApi api) {
    Objects.requireNonNull(api, "The graphics API cannot be null; use FlixelGraphicsApi.WEBGPU for the automatic "
        + "choice.");
    if (device != null) {
      LOG.warn("Flixel.graphics.setApi(...) was called after the graphics context was created, so it has no "
          + "effect. Call it from a boot callback instead.");
      return;
    }
    requestedApi = api;
    this.api = api;
  }

  @Override
  public boolean isDepthZeroToOne() {
    return true;
  }

  @NotNull
  @Override
  public FlixelBatch getBatch() {
    return batch;
  }

  @NotNull
  @Override
  public FlixelGlobalShaderPipeline getGlobalShaderPipeline() {
    return pipeline;
  }

  @Override
  public void beginFrame() {
    Runnable pump = eventPump;
    if (pendingReadbacks > 0 && pump != null) {
      // Let finished texture readbacks call back. The pump is the GPU instance's event processing.
      pump.run();
    }
    long now = System.nanoTime();
    long delta = now - lastFrameNanos;
    lastFrameNanos = now;
    frameStartNanos = now;
    double instantFps = 1_000_000_000.0 / Math.max(1L, delta);
    averageFps = (averageFps * (1 - smoothingFactor)) + (instantFps * smoothingFactor);

    stats.beginFrame();
    if (surfaceDirty) {
      configureSurface();
      surfaceDirty = false;
    }
    frameActive = acquireBackBuffer();
    if (!frameActive) {
      return;
    }
    vertexRing.reset();
    uniformRing.reset();
    ringEpoch++;
    encoder = encoder == null ? device.createCommandEncoder(null) : device.createCommandEncoder(null, encoder);
    passOpen = false;
    externalPass = false;
    sceneActive = false;
    sceneDrawn = false;
    depth = 1;
    initLevel(0, surfaceView, surfaceFormat, backBufferWidth, backBufferHeight, null);
    setClear(0, 0f, 0f, 0f, 1f);
  }

  private boolean acquireBackBuffer() {
    if (surfaceDetached) {
      return false;
    }
    if (surface == null) {
      surfaceView = headlessView;
      return true;
    }
    surface.getCurrentTexture(surfaceTexture);
    GpuSurfaceGetCurrentTextureStatus status = surfaceTexture.status;
    if (status == GpuSurfaceGetCurrentTextureStatus.SUCCESS_SUBOPTIMAL) {
      surfaceDirty = true;
    } else if (status != GpuSurfaceGetCurrentTextureStatus.SUCCESS_OPTIMAL) {
      if (status == GpuSurfaceGetCurrentTextureStatus.OUTDATED || status == GpuSurfaceGetCurrentTextureStatus.LOST) {
        surfaceDirty = true;
      }
      return false;
    }
    if (surfaceTexture.texture == null) {
      return false;
    }
    surfaceView = surfaceView == null ? surfaceTexture.texture.createView(null)
        : surfaceTexture.texture.createView(null, surfaceView);
    return true;
  }

  @Override
  public void endFrame() {
    if (!frameActive) {
      return;
    }
    if (externalPass) {
      LOG.warn("The frame ended inside an external pass; call endExternalPass() before the frame ends.");
      externalPass = false;
    }
    while (depth > 1) {
      popTarget();
    }
    if (sceneActive) {
      endScene();
    }
    finishLevel(0);
    endPass();
    submitCommands();
    finishCapture();
    long presentStart = System.nanoTime();
    if (surface != null) {
      surface.present();
    }
    long end = System.nanoTime();
    stats.cpuMs = (presentStart - frameStartNanos) / 1_000_000f;
    stats.presentMs = (end - presentStart) / 1_000_000f;
    stats.vertexBytes = (int) vertexRing.getAllocator().getUsed();
    stats.uniformBytes = (int) uniformRing.getAllocator().getUsed();
    stats.pipelines = pipelines.getPipelineCount();
    stats.textures = textures.getSize();
    stats.ringBytes = VERTEX_RING_BYTES + UNIFORM_RING_BYTES;
    stats.endFrame();
    frameActive = false;
    if (statsEnabled) {
      statsLog.tick(end, stats, api);
    }
  }

  @Override
  public void beginCameraPass() {
    // A camera pass continues drawing into the current level. The clear (if any) is already queued on the level,
    // so there is nothing to start here; each camera sets its own viewport right after this call.
  }

  private void initLevel(int level, GpuTextureView view, GpuTextureFormat format, int width, int height,
      @Nullable FlixelGpuRenderTarget target) {
    levelView[level] = view;
    levelFormat[level] = format;
    levelTarget[level] = target;
    levelWidth[level] = width;
    levelHeight[level] = height;
    viewX[level] = 0;
    viewY[level] = 0;
    viewW[level] = width;
    viewH[level] = height;
    cutEnabled[level] = false;
    clearPending[level] = false;
    stateDirty = true;
  }

  private void setClear(int level, float r, float g, float b, float a) {
    clearPending[level] = true;
    int at = level * 4;
    clearColor[at] = r;
    clearColor[at + 1] = g;
    clearColor[at + 2] = b;
    clearColor[at + 3] = a;
  }

  private void copyLevel(int from, int to) {
    levelView[to] = levelView[from];
    levelFormat[to] = levelFormat[from];
    levelTarget[to] = levelTarget[from];
    levelWidth[to] = levelWidth[from];
    levelHeight[to] = levelHeight[from];
    viewX[to] = viewX[from];
    viewY[to] = viewY[from];
    viewW[to] = viewW[from];
    viewH[to] = viewH[from];
    cutX[to] = cutX[from];
    cutY[to] = cutY[from];
    cutW[to] = cutW[from];
    cutH[to] = cutH[from];
    cutEnabled[to] = cutEnabled[from];
    clearPending[to] = clearPending[from];
    System.arraycopy(clearColor, from * 4, clearColor, to * 4, 4);
    stateDirty = true;
  }

  /**
   * Makes sure a render pass is open on the current level, beginning one with the level's pending load
   * operation if needed.
   */
  private void ensurePass() {
    if (passOpen) {
      return;
    }
    requireNoExternalPass();
    int level = depth - 1;
    GpuRenderPassColorAttachment color = passDescriptor.colorAttachments[0];
    color.view = levelView[level];
    color.storeOp = GpuStoreOp.STORE;
    if (clearPending[level]) {
      color.loadOp = GpuLoadOp.CLEAR;
      color.clearValue.r = clearColor[level * 4];
      color.clearValue.g = clearColor[level * 4 + 1];
      color.clearValue.b = clearColor[level * 4 + 2];
      color.clearValue.a = clearColor[level * 4 + 3];
      clearPending[level] = false;
    } else {
      color.loadOp = GpuLoadOp.LOAD;
    }
    passDescriptor.colorAttachmentCount = 1;
    pass = pass == null ? encoder.beginRenderPass(passDescriptor) : encoder.beginRenderPass(passDescriptor, pass);
    passOpen = true;
    passLevel = level;
    stateDirty = true;
    lastPipeline = null;
    stats.addPass();
  }

  private void endPass() {
    if (passOpen) {
      pass.end();
      passOpen = false;
    }
  }

  /** Runs a clear-only pass when a level was cleared but never drawn to, so the clear is not lost. */
  private void finishLevel(int level) {
    if (clearPending[level] && levelView[level] != null) {
      endPass();
      int saved = depth;
      depth = level + 1;
      ensurePass();
      endPass();
      depth = saved;
    }
  }

  private void submitCommands() {
    commands = commands == null ? encoder.finish(null) : encoder.finish(null, commands);
    submitArray[0] = commands;
    queue.submit(submitArray, 1);
    stats.addSubmit();
  }

  /**
   * Submits the commands recorded so far and rewinds the rings, so a ring that ran full can be filled again.
   *
   * <p>The queue runs writes and submits in order, so the new frame data cannot overwrite data the submitted
   * commands still read. The render pass, if one was open, is reopened with a load operation on the next draw.
   *
   * <p>While an external pass is open (between {@link #beginExternalPass()} and {@link #endExternalPass()}) this
   * method does nothing, so the command encoder handed to the caller stays valid until the external pass ends.
   */
  public void restartCommands() {
    if (!frameActive || externalPass) {
      return;
    }
    endPass();
    submitCommands();
    encoder = device.createCommandEncoder(null, encoder);
    vertexRing.reset();
    uniformRing.reset();
    ringEpoch++;
  }

  /**
   * Hands the frame's command encoder to your own code so it can record its own render passes in the middle of
   * the frame.
   *
   * <p>Think of the frame as one long recording. The renderer normally holds the pen the whole time; this method
   * makes it finish its current sentence (any quads still waiting in the batch are drawn first, so nothing changes
   * order), put the pen down, and pass it to you. You record whatever passes you like with your own pipelines and
   * your own color and depth attachments, then give the pen back with {@link #endExternalPass()}. The renderer
   * picks up where it left off: its next draw reopens a pass on the same target with a load operation, so
   * everything drawn before is kept.
   *
   * <p>This is meant for work the sprite batch cannot express, such as a custom post-processing step, a
   * video frame conversion, or any pass that needs its own pipeline layout or a depth buffer. A common pattern is
   * to render into the texture of a render target from {@link #createRenderTarget(int, int)} (see
   * {@link FlixelGpuRenderTarget#getGpuTexture()}) and then draw that texture with the batch like any other.
   *
   * <h4>Where it may be called</h4>
   *
   * <p>Only while a frame is being recorded, which is whenever {@link #isFrameActive()} returns {@code true}. Every
   * platform runner begins the renderer's frame before the game's own frame starts and ends it after the game's
   * frame ends, so the frame is active during every manager hook of the frame, including the update and all of
   * the draw hooks. Two places work best:
   *
   * <ul>
   *   <li>A manager's draw hook ordered before the render manager (whose order is
   *       {@code FlixelManager.ORDER_RENDER}), or its pre-draw hook. Work recorded there runs before any camera
   *       draws, so the cameras can sample what it produced in the same frame.</li>
   *   <li>An object's {@code draw(batch)}. That runs inside a camera pass while the batch is begun. This method
   *       flushes the batch's pending quads itself, and the batch stays begun, so the object can keep drawing
   *       through the batch after {@link #endExternalPass()}.</li>
   * </ul>
   *
   * <p>The current framework target (the screen, a camera's surface, or an active render target) is not handed
   * to you directly; render into textures you own or into a render target you are not drawing into with the
   * batch right now. A clear that was requested on the current target but not yet applied is applied before this
   * method returns, so it can never land on top of your work later.
   *
   * <h4>Rules while the external pass is open</h4>
   *
   * <ul>
   *   <li>End every pass you begin on the encoder before calling {@link #endExternalPass()}.</li>
   *   <li>Do not draw through the batch, end a render target, or otherwise make the renderer record commands.
   *       Anything that would open a renderer pass throws an {@link IllegalStateException} instead of corrupting
   *       the frame.</li>
   *   <li>Do not finish or release the encoder. The renderer submits it when the frame ends.</li>
   *   <li>The encoder stays valid until {@link #endExternalPass()}: {@link #restartCommands()} does nothing while
   *       the external pass is open, so it is never swapped underneath you. After the external pass ends, do not
   *       keep using the encoder, because the renderer may replace it when its buffers run full.</li>
   * </ul>
   *
   * <p>Example:
   *
   * <pre>{@code
   * FlixelGpuGraphics gpu = (FlixelGpuGraphics) Flixel.graphics;
   * GpuCommandEncoder encoder = gpu.beginExternalPass();
   *
   * // Fields set up once, reused every frame so nothing is allocated here.
   * passDescriptor.colorAttachments[0].view = target.getGpuTexture().getView();
   * passDescriptor.colorAttachments[0].loadOp = GpuLoadOp.CLEAR;
   * passDescriptor.colorAttachments[0].storeOp = GpuStoreOp.STORE;
   * passDescriptor.depthStencilAttachment = myDepthAttachment;
   * myPass = myPass == null ? encoder.beginRenderPass(passDescriptor)
   *     : encoder.beginRenderPass(passDescriptor, myPass);
   * myPass.setPipeline(myPipeline);
   * myPass.draw(3, 1, 0, 0);
   * myPass.end();
   *
   * gpu.endExternalPass();
   * }</pre>
   *
   * @return The frame's command encoder, valid until {@link #endExternalPass()}.
   * @throws IllegalStateException If no frame is being recorded, or an external pass is already open.
   */
  @NotNull
  public GpuCommandEncoder beginExternalPass() {
    if (!frameActive) {
      throw new IllegalStateException("An external pass can only begin while a frame is being recorded.");
    }
    if (externalPass) {
      throw new IllegalStateException("An external pass is already open; call endExternalPass() first.");
    }
    batch.flush();
    finishLevel(depth - 1);
    endPass();
    externalPass = true;
    return encoder;
  }

  /**
   * Gives the command encoder back to the renderer after {@link #beginExternalPass()}.
   *
   * <p>Every pass recorded on the encoder must already be ended. The renderer's next draw opens a new pass on the
   * current target with a load operation, so the target keeps what was drawn on it before, and the viewport,
   * scissor, pipeline and bindings are set again from scratch, because the external passes may have changed them.
   * A clear requested after this call still applies to that next pass as usual.
   *
   * @throws IllegalStateException If no external pass is open.
   */
  public void endExternalPass() {
    if (!externalPass) {
      throw new IllegalStateException("No external pass is open; call beginExternalPass() first.");
    }
    externalPass = false;
    stateDirty = true;
    lastPipeline = null;
  }

  private void requireNoExternalPass() {
    if (externalPass) {
      throw new IllegalStateException("The renderer cannot draw while an external pass is open; call "
          + "endExternalPass() first.");
    }
  }

  @NotNull
  @Override
  public FlixelTexture createTexture(int width, int height) {
    return new FlixelGpuTexture(this, Math.max(1, width), Math.max(1, height), 0L);
  }

  @NotNull
  @Override
  public FlixelTexture createTexture(int width, int height, @NotNull ByteBuffer rgba) {
    ByteBuffer copy = ByteBuffer.allocateDirect(width * height * 4);
    rgba.position(0).limit(width * height * 4);
    copy.put(rgba).flip();
    return new FlixelGpuTexture(this, new FlixelImage(width, height, copy));
  }

  @NotNull
  @Override
  public FlixelTexture createTexture(@NotNull FlixelImage image) {
    return new FlixelGpuTexture(this, image);
  }

  @Override
  public boolean supportsReadPixels() {
    return device != null;
  }

  /**
   * Copies a rectangle of a texture back to the CPU.
   *
   * <p>The texture is copied into a buffer the CPU can map. WebGPU needs every row of that buffer to start at a
   * multiple of 256 bytes, so the buffer is wider than the picture and the callback receives the padded row size.
   * The copy is queued behind everything already submitted, then {@code mapAsync} waits for it. On desktop and
   * Android the callback runs when {@link #beginFrame()} pumps the GPU's events, which happens every frame while a
   * request is pending, so the answer arrives within a few frames. In the browser the callback arrives on its own.
   *
   * <p>Compressed (block) textures cannot be read this way and report {@code null} pixels. The callback is always
   * called exactly once, and always on the thread that pumps events.
   *
   * @param texture A texture created by this renderer.
   * @param x Left edge of the rectangle in pixels. Clamped to the texture.
   * @param y Top edge of the rectangle in pixels. Clamped to the texture.
   * @param width Width of the rectangle in pixels. Clamped to the texture.
   * @param height Height of the rectangle in pixels. Clamped to the texture.
   * @param callback Receives the pixels, valid only during the call, or {@code null}.
   */
  @Override
  public void readPixels(@NotNull FlixelTexture texture, int x, int y, int width, int height,
      @NotNull FlixelPixelReadback callback) {
    if (device == null || !(texture instanceof FlixelGpuTexture source) || source.isDestroyed()
        || source.isCompressed()) {
      callback.onPixels(null, 0, 0, 0);
      return;
    }
    int left = Math.max(0, Math.min(x, source.getWidth() - 1));
    int top = Math.max(0, Math.min(y, source.getHeight() - 1));
    int w = Math.max(1, Math.min(width, source.getWidth() - left));
    int h = Math.max(1, Math.min(height, source.getHeight() - top));
    int rowBytes = (w * 4 + READBACK_ROW_ALIGNMENT - 1) / READBACK_ROW_ALIGNMENT * READBACK_ROW_ALIGNMENT;
    long size = (long) rowBytes * h;
    if (size > MAX_READBACK_BYTES) {
      LOG.warn("A {}x{} readback needs {} bytes, which is more than the {} byte limit.", w, h, size,
          MAX_READBACK_BYTES);
      callback.onPixels(null, 0, 0, 0);
      return;
    }
    GpuBuffer staging;
    synchronized (gpuLock) {
      GpuBufferDescriptor descriptor = new GpuBufferDescriptor();
      descriptor.label = "flixel readback";
      descriptor.usage = GpuBufferUsage.COPY_DST | GpuBufferUsage.MAP_READ;
      descriptor.size = size;
      staging = device.createBuffer(descriptor);

      GpuTexelCopyTextureInfo from = new GpuTexelCopyTextureInfo();
      from.texture = source.getGpuTexture();
      from.origin.x = left;
      from.origin.y = top;
      from.aspect = GpuTextureAspect.ALL;
      GpuTexelCopyBufferInfo to = new GpuTexelCopyBufferInfo();
      to.buffer = staging;
      to.layout.bytesPerRow = rowBytes;
      to.layout.rowsPerImage = h;
      GpuExtent3D extent = new GpuExtent3D();
      extent.width = w;
      extent.height = h;
      extent.depthOrArrayLayers = 1;

      GpuCommandEncoder copy = device.createCommandEncoder(null);
      copy.copyTextureToBuffer(from, to, extent);
      GpuCommandBuffer finished = copy.finish(null);
      queue.submit(new GpuCommandBuffer[] { finished }, 1);

      GpuCallbackMode mode = eventPump != null ? GpuCallbackMode.ALLOW_PROCESS_EVENTS
          : GpuCallbackMode.ALLOW_SPONTANEOUS;
      pendingReadbacks++;
      try {
        staging.mapAsync(GpuMapMode.READ, 0L, size, mode, (status, message) -> {
          pendingReadbacks--;
          deliverReadback(staging, status, message, size, w, h, rowBytes, callback);
        });
      } catch (RuntimeException e) {
        // A browser rejects a map it does not like right away, so give up on this read instead of failing the frame.
        pendingReadbacks--;
        LOG.warn("Could not start reading back a texture: {}", e.toString());
        staging.destroy();
        callback.onPixels(null, 0, 0, 0);
      }
    }
  }

  @Override
  public void releaseReadbackBuffers() {
    readbackCopy = null;
  }

  @Override
  public boolean supportsCapture() {
    return device != null;
  }

  /**
   * Keeps the scene of the next finished frame and copies it back to the CPU.
   *
   * <p>The renderer normally draws the scene straight onto the window's back buffer, which cannot be read back.
   * While a capture is waiting, the next frame draws the scene into its own render target instead (the same one
   * it uses for a render resolution), copies the target to the window as usual, and, right after that frame's
   * commands are submitted, reads the target back with {@link #readPixels}. That makes the picture exactly the
   * scene the game drew, before anything that is drawn on the window afterwards (such as the debugger's outlines),
   * and costs one extra full-screen copy for that single frame.
   *
   * <p>A second call before the first finished answers the first callback with {@code null}. The callback is
   * called exactly once, on the thread that pumps the GPU's events.
   *
   * @param callback Receives the pixels, valid only during the call, or {@code null}.
   */
  @Override
  public void captureScene(@NotNull FlixelPixelReadback callback) {
    if (device == null) {
      callback.onPixels(null, 0, 0, 0);
      return;
    }
    FlixelPixelReadback older = pendingCapture;
    pendingCapture = callback;
    if (older != null) {
      older.onPixels(null, 0, 0, 0);
    }
  }

  /** Reads the scene target back when a capture is waiting and the frame that just ended drew into it. */
  private void finishCapture() {
    FlixelPixelReadback callback = pendingCapture;
    if (callback == null) {
      return;
    }
    pendingCapture = null;
    FlixelGpuRenderTarget target = sceneTarget;
    if (!sceneDrawn || target == null) {
      callback.onPixels(null, 0, 0, 0);
      return;
    }
    readPixels(target.getTexture(), 0, 0, sceneWidth, sceneHeight, callback);
  }

  /**
   * Finishes a readback once the staging buffer is mapped: copies the bytes out, releases the buffer, and calls back.
   *
   * <p>The bytes are copied with {@code readMappedRange} instead of being read through a mapped pointer, because the
   * browser has no pointers into GPU memory (its mapped range is a copy), so the pointer form only works natively.
   * Whatever goes wrong, including a callback that throws, is logged and never escapes, because on the web an
   * exception inside a promise handler becomes an unhandled rejection that stops the game.
   */
  private void deliverReadback(GpuBuffer staging, GpuMapAsyncStatus status, String message, long size, int w, int h,
      int rowBytes, FlixelPixelReadback callback) {
    ByteBuffer pixels = null;
    try {
      if (status == GpuMapAsyncStatus.SUCCESS) {
        ByteBuffer copy = readbackCopy;
        if (copy == null || copy.capacity() < size) {
          // Drop the old one first so a big buffer never exists twice. Allocating a multi-megabyte direct buffer for
          // every readback exhausts the heap of the web backend, so the buffer is kept and only ever grows.
          readbackCopy = null;
          copy = ByteBuffer.allocateDirect((int) size);
          readbackCopy = copy;
        }
        copy.clear().limit((int) size);
        if (staging.readMappedRange(0L, copy) == GpuStatus.SUCCESS) {
          pixels = copy;
        } else {
          LOG.warn("Could not copy the mapped texture readback.");
        }
      } else {
        LOG.warn("Reading back a texture failed: {} {}", status, message);
      }
    } catch (RuntimeException | OutOfMemoryError e) {
      LOG.warn("Could not copy a texture readback: {}", e.toString());
    } finally {
      try {
        if (status == GpuMapAsyncStatus.SUCCESS) {
          staging.unmap();
        }
        staging.destroy();
      } catch (RuntimeException e) {
        LOG.warn("Could not release a readback buffer: {}", e.toString());
      }
    }
    try {
      if (pixels != null) {
        callback.onPixels(pixels, w, h, rowBytes);
      } else {
        callback.onPixels(null, 0, 0, 0);
      }
    } catch (RuntimeException e) {
      LOG.warn("A readback callback failed: {}", e.toString());
    }
  }

  @Nullable
  @Override
  public FlixelImage decodeImage(@NotNull ByteBuffer encoded) {
    return decoder != null ? decoder.decode(encoded) : null;
  }

  /**
   * Uploads a KTX2 file, keeping it compressed on the GPU.
   *
   * <p>This is {@link #prepareCompressedTexture(ByteBuffer)} followed by
   * {@link #createTexture(FlixelGpuCompressedImage)} on the calling thread. When the file cannot be used, the reason
   * is logged and {@code null} is returned.
   *
   * @param container The whole KTX2 file.
   * @return The texture, or {@code null} when the file is invalid or needs something this device or platform lacks.
   */
  @Nullable
  @Override
  public FlixelTexture createCompressedTexture(@NotNull ByteBuffer container) {
    FlixelGpuCompressedImage image;
    try {
      image = prepareCompressedTexture(container);
    } catch (IllegalArgumentException e) {
      LOG.warn("Could not use a compressed texture: {}", e.getMessage());
      return null;
    }
    return createTexture(image);
  }

  /**
   * Reads a KTX2 file into an image that is ready to upload, transcoding Basis Universal data for this GPU.
   *
   * <p>This is the slow half of loading a compressed texture, and it only uses the CPU, so an asset loader runs it
   * on a background thread and then calls {@link #createTexture(FlixelGpuCompressedImage)} on the render thread.
   * The target format depends on what the current device supports (see {@link #isBlockFormatSupported}); see
   * {@link FlixelKtx2} for the files that can be read.
   *
   * <pre>{@code
   * // On a loading thread:
   * FlixelGpuCompressedImage image = graphics.prepareCompressedTexture(fileBytes);
   * // Later, on the render thread:
   * FlixelTexture texture = graphics.createTexture(image);
   * }</pre>
   *
   * @param container The whole KTX2 file. A file in a GPU format is uploaded straight from this buffer, so it must
   *     stay unchanged until {@link #createTexture(FlixelGpuCompressedImage)} runs.
   * @return The prepared image.
   * @throws IllegalArgumentException When the file cannot be used. The message says why.
   */
  @NotNull
  public FlixelGpuCompressedImage prepareCompressedTexture(@NotNull ByteBuffer container) {
    return FlixelKtx2.decode(container, blockFormats, basisTranscoder);
  }

  /**
   * Uploads a prepared image, with all of its mip levels.
   *
   * @param image An image from {@link #prepareCompressedTexture(ByteBuffer)}.
   * @return The texture. Drawing it works like any other texture; see {@link FlixelGpuTexture} for how its size is
   *     reported.
   */
  @NotNull
  public FlixelTexture createTexture(@NotNull FlixelGpuCompressedImage image) {
    return new FlixelGpuTexture(this, image);
  }

  /**
   * Returns whether the current device can sample textures in a format.
   *
   * <p>The answer can change after a device loss, because the new device may come from another adapter.
   *
   * @param format The format.
   * @return {@code true} if textures in that format can be created and drawn.
   */
  public boolean isBlockFormatSupported(@NotNull FlixelGpuBlockFormat format) {
    return (blockFormats & format.bit()) != 0;
  }

  @NotNull
  @Override
  public FlixelRenderTarget createRenderTarget(int width, int height) {
    return new FlixelGpuRenderTarget(this, width, height);
  }

  GpuTexture createRawTexture(int width, int height, GpuTextureFormat format, int levels, long extraUsage) {
    synchronized (gpuLock) {
      textureDescriptor.reset();
      textureDescriptor.label = "flixel texture";
      // COPY_SRC lets tools such as the debugger read the pixels back (see readPixels()).
      textureDescriptor.usage = GpuTextureUsage.TEXTURE_BINDING | GpuTextureUsage.COPY_DST
          | GpuTextureUsage.COPY_SRC | extraUsage;
      textureDescriptor.dimension = GpuTextureDimension.D2;
      textureDescriptor.size.width = width;
      textureDescriptor.size.height = height;
      textureDescriptor.size.depthOrArrayLayers = 1;
      textureDescriptor.format = format;
      textureDescriptor.mipLevelCount = levels;
      return device.createTexture(textureDescriptor);
    }
  }

  void writeLevel(GpuTexture target, FlixelGpuCompressedImage image, int level) {
    FlixelGpuBlockFormat format = image.getFormat();
    // Every level is copied as whole blocks, so the copy covers the level's padded size.
    int blocksWide = format.blocks(image.getWidth() >> level);
    int blocksHigh = format.blocks(image.getHeight() >> level);
    ByteBuffer data = image.getData();
    synchronized (gpuLock) {
      data.limit(image.getOffset(level) + image.getSize(level)).position(image.getOffset(level));
      copyDestination.reset();
      copyDestination.texture = target;
      copyDestination.mipLevel = level;
      copyDestination.aspect = GpuTextureAspect.ALL;
      copyLayout.reset();
      copyLayout.bytesPerRow = blocksWide * format.getBlockBytes();
      copyLayout.rowsPerImage = blocksHigh;
      copyExtent.width = blocksWide * format.getBlockSize();
      copyExtent.height = blocksHigh * format.getBlockSize();
      copyExtent.depthOrArrayLayers = 1;
      queue.writeTexture(copyDestination, data, copyLayout, copyExtent);
      data.clear();
    }
  }

  void writePixels(GpuTexture target, int x, int y, int width, int height, ByteBuffer pixels) {
    synchronized (gpuLock) {
      pixels.position(0).limit(width * height * 4);
      copyDestination.reset();
      copyDestination.texture = target;
      copyDestination.origin.x = x;
      copyDestination.origin.y = y;
      copyDestination.aspect = GpuTextureAspect.ALL;
      copyLayout.reset();
      copyLayout.bytesPerRow = width * 4;
      copyLayout.rowsPerImage = height;
      copyExtent.width = width;
      copyExtent.height = height;
      copyExtent.depthOrArrayLayers = 1;
      queue.writeTexture(copyDestination, pixels, copyLayout, copyExtent);
    }
  }

  GpuBindGroup createTextureGroup(GpuTextureView view, boolean smooth) {
    synchronized (gpuLock) {
      return pipelines.createTextureGroup(uniformRing.getBuffer(), view, smooth);
    }
  }

  long registerTexture(FlixelGpuTexture texture) {
    synchronized (gpuLock) {
      long id = nextTextureId++;
      textures.put(id, texture);
      stats.textureBytes += texture.getByteSize();
      return id;
    }
  }

  void unregisterTexture(FlixelGpuTexture texture) {
    synchronized (gpuLock) {
      textures.remove(texture.getId());
      stats.textureBytes -= texture.getByteSize();
    }
  }

  /**
   * Looks up a live texture by the id {@link FlixelTexture#getHandle()} returned.
   *
   * @param id The texture id.
   * @return The texture, or {@code null} when it was destroyed or never existed.
   */
  @Nullable
  public FlixelGpuTexture getTexture(long id) {
    synchronized (gpuLock) {
      return textures.get(id);
    }
  }

  void pushTarget(@NotNull FlixelGpuRenderTarget target) {
    if (!frameActive || depth >= MAX_LEVELS) {
      return;
    }
    endPass();
    int level = depth++;
    FlixelGpuTexture tex = target.getGpuTexture();
    initLevel(level, tex.getView(), GpuTextureFormat.RGBA8_UNORM, tex.getWidth(), tex.getHeight(), target);
    setClear(level, 0f, 0f, 0f, 0f);
  }

  void popTarget() {
    if (!frameActive || depth <= 1) {
      return;
    }
    finishLevel(depth - 1);
    endPass();
    depth--;
    stateDirty = true;
  }

  @Override
  public void setRenderResolution(int width, int height) {
    if (width < 1 || height < 1) {
      clearRenderResolution();
      return;
    }
    renderWidth = width;
    renderHeight = height;
    renderResolutionEnabled = true;
    if (!windowedRenderResolution && !Flixel.window.isFullscreen()) {
      Flixel.window.setSize(width, height);
    }
  }

  @Override
  public void clearRenderResolution() {
    renderResolutionEnabled = false;
  }

  @Override
  public boolean isRenderResolutionEnabled() {
    return renderResolutionEnabled;
  }

  @Override
  public int getRenderWidth() {
    return renderResolutionEnabled ? renderWidth : backBufferWidth;
  }

  @Override
  public int getRenderHeight() {
    return renderResolutionEnabled ? renderHeight : backBufferHeight;
  }

  @Override
  public void setRenderScale(float scale) {
    renderScale = FlixelMath.clamp(scale, MIN_RENDER_SCALE, MAX_RENDER_SCALE);
  }

  @Override
  public float getRenderScale() {
    return renderScale;
  }

  @Override
  public void setRenderSmooth(boolean smooth) {
    renderSmooth = smooth;
    if (sceneTarget != null) {
      sceneTarget.getTexture().setSmooth(smooth);
    }
  }

  @Override
  public boolean isRenderSmooth() {
    return renderSmooth;
  }

  @Override
  public int getSceneWidth() {
    return sceneSize(true);
  }

  @Override
  public int getSceneHeight() {
    return sceneSize(false);
  }

  /**
   * Returns one side of the surface the scene is drawn into this frame.
   *
   * <p>In fullscreen with a render resolution set, the scene is drawn at that resolution and stretched to the
   * monitor. Otherwise (windowed, where the window already is the resolution, or no resolution set) it starts
   * from the back buffer. A platform that cannot resize its own window turns on
   * {@link #setWindowedRenderResolution(boolean)}, and then a set resolution always applies. The render scale is
   * applied on top of either.
   */
  private int sceneSize(boolean horizontal) {
    boolean fixed = renderResolutionEnabled && (windowedRenderResolution || Flixel.window.isFullscreen());
    int base;
    if (horizontal) {
      base = fixed ? renderWidth : backBufferWidth;
    } else {
      base = fixed ? renderHeight : backBufferHeight;
    }
    return Math.max(1, Math.round(base * renderScale));
  }

  @Override
  public void beginScene() {
    if (!frameActive) {
      return;
    }
    int width = sceneSize(true);
    int height = sceneSize(false);
    if (width == backBufferWidth && height == backBufferHeight && pendingCapture == null) {
      disposeSceneTarget();
      return;
    }
    if (width != sceneWidth || height != sceneHeight) {
      sceneWidth = width;
      sceneHeight = height;
      sceneTargetDirty = true;
    }
    ensureSceneTarget();
    endPass();
    copyLevel(0, SPARE);
    FlixelGpuTexture tex = sceneTarget.getGpuTexture();
    initLevel(0, tex.getView(), GpuTextureFormat.RGBA8_UNORM, sceneWidth, sceneHeight, sceneTarget);
    setClear(0, 0f, 0f, 0f, 0f);
    sceneActive = true;
    float ww = Math.max(1, backBufferWidth);
    float wh = Math.max(1, backBufferHeight);
    compositeScale = Math.min(ww / sceneWidth, wh / sceneHeight);
    compositeOffsetX = (ww - sceneWidth * compositeScale) / 2f;
    compositeOffsetY = (wh - sceneHeight * compositeScale) / 2f;
  }

  @Override
  public void endScene() {
    if (!sceneActive) {
      return;
    }
    while (depth > 1) {
      popTarget();
    }
    finishLevel(0);
    endPass();
    sceneActive = false;
    sceneDrawn = true;
    FlixelGpuRenderTarget scene = sceneTarget;
    copyLevel(SPARE, 0);
    viewX[0] = 0;
    viewY[0] = 0;
    viewW[0] = Math.max(1, backBufferWidth);
    viewH[0] = Math.max(1, backBufferHeight);
    cutEnabled[0] = false;
    if (scene == null) {
      return;
    }
    float dstX = compositeOffsetX;
    float dstY = compositeOffsetY;
    float dstW = sceneWidth * compositeScale;
    float dstH = sceneHeight * compositeScale;
    compositeOrtho.setToOrtho2DYDown(0, 0, backBufferWidth, backBufferHeight, true);
    FlixelTexture texture = scene.getTexture();
    batch.setProjection(compositeOrtho);
    batch.setBlendMode(FlixelBlendMode.NONE);
    batch.setColor(1f, 1f, 1f, 1f);
    batch.begin();
    batch.draw(texture, dstX, dstY, dstW, dstH);
    batch.end();
    batch.setBlendMode(FlixelBlendMode.NORMAL);
  }

  private void ensureSceneTarget() {
    if (sceneTarget != null && !sceneTargetDirty) {
      return;
    }
    disposeSceneTarget();
    sceneTarget = new FlixelGpuRenderTarget(this, sceneWidth, sceneHeight);
    sceneTarget.getTexture().setSmooth(renderSmooth);
    sceneTargetDirty = false;
  }

  private void disposeSceneTarget() {
    if (sceneTarget != null) {
      sceneTarget.destroy();
      sceneTarget = null;
    }
  }

  @Override
  public void clear(float r, float g, float b, float a) {
    if (!frameActive) {
      return;
    }
    int level = depth - 1;
    if (passOpen && passLevel == level) {
      endPass();
    }
    setClear(level, r, g, b, a);
  }

  @Override
  public boolean fillViewOpaque(float r, float g, float b, float a) {
    if (!frameActive) {
      return false;
    }
    int level = depth - 1;
    if (viewX[level] > 0 || viewY[level] > 0 || viewW[level] < levelWidth[level]
        || viewH[level] < levelHeight[level]) {
      return false;
    }
    clear(r, g, b, a);
    return true;
  }

  @Override
  public void setScissor(int x, int y, int width, int height) {
    if (!frameActive) {
      return;
    }
    int level = depth - 1;
    if (sceneActive) {
      int rx = Math.round((x - compositeOffsetX) / compositeScale);
      int ry = Math.round((y - compositeOffsetY) / compositeScale);
      cutX[level] = rx;
      cutW[level] = Math.max(1, Math.round(width / compositeScale));
      cutH[level] = Math.max(1, Math.round(height / compositeScale));
      cutY[level] = sceneHeight - ry - cutH[level];
    } else {
      cutX[level] = x;
      cutW[level] = Math.max(1, width);
      cutH[level] = Math.max(1, height);
      cutY[level] = backBufferHeight - y - cutH[level];
    }
    cutEnabled[level] = true;
    stateDirty = true;
  }

  @Override
  public void clearScissor() {
    if (!frameActive) {
      return;
    }
    cutEnabled[depth - 1] = false;
    stateDirty = true;
  }

  @Override
  public void setViewport(int x, int y, int width, int height) {
    if (!frameActive) {
      return;
    }
    int level = depth - 1;
    if (sceneActive) {
      viewX[level] = Math.round((x - compositeOffsetX) / compositeScale);
      viewY[level] = Math.round((y - compositeOffsetY) / compositeScale);
      viewW[level] = Math.max(1, Math.round(width / compositeScale));
      viewH[level] = Math.max(1, Math.round(height / compositeScale));
    } else {
      viewX[level] = x;
      viewY[level] = y;
      viewW[level] = Math.max(1, width);
      viewH[level] = Math.max(1, height);
    }
    stateDirty = true;
  }

  @Override
  public int getBackBufferWidth() {
    return backBufferWidth;
  }

  @Override
  public int getBackBufferHeight() {
    return backBufferHeight;
  }

  /**
   * Forces the whole back buffer's alpha channel to {@code 1} (fully opaque) without touching the color
   * channels.
   *
   * <p>Called every frame when a transparent framebuffer was requested but transparency is currently off.
   * Without it, a semi-transparent sprite would leave alpha below {@code 1} in the back buffer and let the
   * desktop show through. A full-screen quad is drawn with a blend that keeps the destination color and writes
   * the source alpha.
   */
  @Override
  public void forceOpaqueAlpha() {
    if (!frameActive || sceneActive || opaqueTexture == null || depth != 1 || !transparentFramebuffer) {
      return;
    }
    viewX[0] = 0;
    viewY[0] = 0;
    viewW[0] = backBufferWidth;
    viewH[0] = backBufferHeight;
    cutEnabled[0] = false;
    stateDirty = true;
    float w = backBufferWidth;
    float h = backBufferHeight;
    compositeOrtho.setToOrtho2DYDown(0, 0, w, h, true);
    float white = Float.intBitsToFloat(0xFFFFFFFF);
    putVertex(opaqueVertices, 0, 0f, 0f, 0f, 0f, white);
    putVertex(opaqueVertices, 1, w, 0f, 1f, 0f, white);
    putVertex(opaqueVertices, 2, w, h, 1f, 1f, white);
    putVertex(opaqueVertices, 3, 0f, h, 0f, 1f, white);
    submitQuads(opaqueVertices, 1, opaqueTexture, FlixelGpuBlend.FORCE_ALPHA, null, compositeOrtho, identity);
  }

  private static void putVertex(float[] dst, int index, float x, float y, float u, float v, float color) {
    int at = index * 5;
    dst[at] = x;
    dst[at + 1] = y;
    dst[at + 2] = u;
    dst[at + 3] = v;
    dst[at + 4] = color;
  }

  /**
   * Records one batch of quads into the current render pass.
   *
   * @param verts Interleaved vertex floats (x, y, u, v, packed color) for {@code quadCount} quads.
   * @param quadCount The number of quads to draw.
   * @param texture The texture to draw with, or {@code null} to skip the draw.
   * @param blend A blend id from {@link FlixelGpuBlend}.
   * @param shader The custom shader, or {@code null} for the sprite shader.
   * @param projection The view-projection matrix.
   * @param transform The model transform applied before projection.
   */
  void submitQuads(float @NotNull [] verts, int quadCount, @Nullable FlixelGpuTexture texture, int blend,
      @Nullable FlixelShader shader, @NotNull FlixelMatrix projection, @NotNull FlixelMatrix transform) {
    if (!frameActive || texture == null || texture.isDestroyed() || quadCount <= 0) {
      return;
    }
    requireNoExternalPass();
    FlixelGpuShaderProgram program = resolveProgram(shader);
    int level = depth - 1;
    GpuRenderPipeline gpuPipeline;
    synchronized (gpuLock) {
      gpuPipeline = pipelines.get(blend, levelFormat[level], program);
    }
    if (gpuPipeline == null) {
      return;
    }
    combined.set(projection);
    combined.mul(transform);
    System.arraycopy(combined.val, 0, globals, 0, 16);
    globals[16] = texture.getGpuWidth();
    globals[17] = texture.getGpuHeight();
    globals[18] = 1f / Math.max(1, texture.getGpuWidth());
    globals[19] = 1f / Math.max(1, texture.getGpuHeight());

    int floatCount = quadCount * FlixelGpuBatch.floatsPerQuad();
    long vertexOffset = -1L;
    long globalsOffset = -1L;
    int shaderOffset = -1;
    for (int attempt = 0; attempt < 2; attempt++) {
      vertexOffset = vertexRing.write(queue, verts, floatCount, 4);
      globalsOffset = uniformRing.write(queue, globals, GLOBALS_FLOATS, uniformAlignment);
      shaderOffset = program.uniformOffset(this);
      if (vertexOffset >= 0L && globalsOffset >= 0L && shaderOffset >= 0) {
        break;
      }
      if (attempt == 0) {
        restartCommands();
      }
    }
    if (vertexOffset < 0L || globalsOffset < 0L || shaderOffset < 0) {
      if (!ringWarned) {
        ringWarned = true;
        LOG.warn("A single draw is larger than the GPU ring buffers; it was skipped.");
      }
      return;
    }

    ensurePass();
    applyState();
    if (gpuPipeline != lastPipeline) {
      pass.setPipeline(gpuPipeline);
      lastPipeline = gpuPipeline;
    }
    dynamicOffset[0] = (int) globalsOffset;
    pass.setBindGroup(0, texture.bindGroup(), dynamicOffset, 1);
    GpuBindGroup shaderGroup = program.getBindGroup();
    if (shaderGroup != null) {
      dynamicOffset[0] = shaderOffset;
      pass.setBindGroup(1, shaderGroup, dynamicOffset, 1);
    }
    pass.setVertexBuffer(0, vertexRing.getBuffer(), vertexOffset, (long) quadCount * 80L);
    pass.setIndexBuffer(quadIndices, GpuIndexFormat.UINT16, 0L, (long) quadCount * 12L);
    pass.drawIndexed(quadCount * FlixelGpuBatch.indicesPerQuad(), 1, 0, 0, 0);
    stats.addDraw(quadCount * 2, quadCount * 4);
  }

  /** Applies the viewport and scissor of the current level to the open pass when they changed. */
  private void applyState() {
    if (!stateDirty) {
      return;
    }
    stateDirty = false;
    int level = depth - 1;
    int w = levelWidth[level];
    int h = levelHeight[level];
    int vx = clamp(viewX[level], 0, w - 1);
    int vy = clamp(viewY[level], 0, h - 1);
    int vw = clamp(viewW[level], 1, w - vx);
    int vh = clamp(viewH[level], 1, h - vy);
    pass.setViewport(vx, vy, vw, vh, 0f, 1f);
    if (cutEnabled[level]) {
      int sx = clamp(cutX[level], 0, w - 1);
      int sy = clamp(cutY[level], 0, h - 1);
      pass.setScissorRect(sx, sy, clamp(cutW[level], 1, w - sx), clamp(cutH[level], 1, h - sy));
    } else {
      pass.setScissorRect(0, 0, w, h);
    }
  }

  private static int clamp(int value, int min, int max) {
    return value < min ? min : Math.min(value, Math.max(min, max));
  }

  @NotNull
  private FlixelGpuShaderProgram resolveProgram(@Nullable FlixelShader shader) {
    if (shader != null && shader.getProgram() instanceof FlixelGpuShaderProgram program && program.isValid()) {
      return program;
    }
    return spriteProgram;
  }

  @NotNull
  @Override
  public FlixelShaderProgram compileShaderProgram(@NotNull String name) {
    String path = "shaders/" + name + ".wgsl";
    // Internal files cover the assets folder and the packaged resources on desktop and Android, and the preloaded
    // assets on the web. The asset manager then lets mods replace them.
    String source = null;
    FlixelFile file = Flixel.assets.resolveFile(Flixel.files.internal(path));
    if (file.exists()) {
      source = file.readString();
    }
    if (source == null) {
      LOG.error("Shader '{}' was not found. Put it at {} in the resources or the assets folder.", name, path);
      return FlixelUnsupportedShader.INSTANCE;
    }
    return compile(source, name);
  }

  @NotNull
  @Override
  public FlixelShaderProgram compileShaderSource(@NotNull String wgslSource) {
    return compile(wgslSource, "shader");
  }

  private FlixelShaderProgram compile(String source, String label) {
    if (device == null) {
      return FlixelUnsupportedShader.INSTANCE;
    }
    FlixelGpuShaderProgram program;
    synchronized (gpuLock) {
      program = pipelines.compile(source, label, uniformRing.getBuffer(), eventPump, this);
    }
    return program != null ? program : FlixelUnsupportedShader.INSTANCE;
  }

  /**
   * Returns how many devices this renderer has been initialized with.
   *
   * <p>It goes up by one every time {@link #initialize} runs again after a device loss. Textures and shader programs
   * remember the value they were created with, so they can tell that their GPU objects belong to a dead device.
   *
   * @return The device generation, starting at 1 after the first initialization.
   */
  int getDeviceEpoch() {
    return deviceEpoch;
  }

  void forgetProgram(FlixelGpuShaderProgram program) {
    synchronized (gpuLock) {
      if (pipelines != null) {
        pipelines.forget(program.getId());
      }
    }
  }

  /**
   * Returns how far the rings have been rewound, so shaders know when their uploaded uniforms are gone.
   *
   * @return A number that changes whenever the rings are rewound.
   */
  long getRingEpoch() {
    return ringEpoch;
  }

  /**
   * Copies a shader's uniform bytes into the uniform ring.
   *
   * @param data The bytes.
   * @param size How many bytes to copy.
   * @return The offset to bind, or {@code -1} when the ring is full.
   */
  int uploadUniforms(byte[] data, int size) {
    int padded = (size + 3) & ~3;
    long at = uniformRing.write(queue, data, Math.min(padded, data.length), uniformAlignment);
    return (int) at;
  }

  @NotNull
  @Override
  public FlixelList<FlixelDisplayMode> getDisplayModes() {
    return displayModes;
  }

  @Override
  public boolean isVSync() {
    return vsync;
  }

  @Override
  public void setVSync(boolean enabled) {
    if (vsync != enabled) {
      vsync = enabled;
      surfaceDirty = true;
    }
  }

  @Override
  public int getFps() {
    return (int) averageFps;
  }

  @Override
  public int getTargetFps() {
    return targetFps;
  }

  @Override
  public void setTargetFps(int fps) {
    targetFps = Math.max(0, fps);
  }

  /**
   * Gives the renderer a way to let pending GPU callbacks run while it waits for a shader to be validated.
   *
   * <p>The desktop passes {@code instance::processEvents}. The web leaves it unset, because the browser delivers
   * callbacks on its own, and shader errors then show up in the log a moment later.
   *
   * @param pump The pump, or {@code null}.
   */
  public void setEventPump(@Nullable Runnable pump) {
    this.eventPump = pump;
  }

  /**
   * Releases every GPU resource. The renderer cannot be used afterwards.
   */
  public void dispose() {
    if (device == null) {
      return;
    }
    frameActive = false;
    externalPass = false;
    pipeline.dispose();
    disposeSceneTarget();
    if (opaqueTexture != null) {
      opaqueTexture.destroy();
      opaqueTexture = null;
    }
    if (spriteProgram != null) {
      spriteProgram.destroy();
      spriteProgram = null;
    }
    pipelines.release();
    quadIndices.release();
    vertexRing.release();
    uniformRing.release();
    if (headlessView != null) {
      headlessView.release();
      headlessTexture.release();
      headlessView = null;
    }
    if (surfaceView != null && surface != null) {
      surfaceView.release();
      surfaceView = null;
    }
    if (pass != null) {
      pass.release();
    }
    if (encoder != null) {
      encoder.release();
    }
    if (commands != null) {
      commands.release();
    }
    if (surface != null) {
      surface.unconfigure();
      surface.release();
    }
    queue.release();
    device.destroy();
    device.release();
    adapter.release();
    device = null;
  }

  /**
   * Returns the frame counters the remote debugger shows.
   *
   * @return The live stats object.
   */
  @Override
  @NotNull
  public FlixelRenderStats getStats() {
    return stats;
  }

  /**
   * Returns the description of the GPU in use.
   *
   * @return The adapter info, filled in by {@link #initialize}.
   */
  @NotNull
  public GpuAdapterInfo getAdapterInfo() {
    return adapterInfo;
  }

  /**
   * Returns the format of the back buffer.
   *
   * @return The surface format.
   */
  @NotNull
  public GpuTextureFormat getSurfaceFormat() {
    return surfaceFormat;
  }

  /**
   * Returns the device, for advanced use such as custom pipelines.
   *
   * @return The device, or {@code null} before {@link #initialize}.
   */
  @Nullable
  public GpuDevice getDevice() {
    return device;
  }

  /**
   * Returns the queue.
   *
   * @return The queue, or {@code null} before {@link #initialize}.
   */
  @Nullable
  public GpuQueue getQueue() {
    return queue;
  }

  /**
   * Returns whether a frame is being recorded, which is {@code false} when the surface could not give a back
   * buffer this frame.
   *
   * @return {@code true} between a successful {@link #beginFrame()} and {@link #endFrame()}.
   */
  public boolean isFrameActive() {
    return frameActive;
  }

  /**
   * Returns whether code outside the renderer currently holds the frame's command encoder.
   *
   * @return {@code true} between {@link #beginExternalPass()} and {@link #endExternalPass()}.
   */
  public boolean isExternalPassActive() {
    return externalPass;
  }

  /**
   * Returns the image decoder.
   *
   * @return The decoder, or {@code null}.
   */
  @Nullable
  public FlixelImageDecoder getImageDecoder() {
    return decoder;
  }

  /**
   * Sets how encoded images are decoded.
   *
   * @param decoder The decoder.
   */
  public void setImageDecoder(@Nullable FlixelImageDecoder decoder) {
    this.decoder = decoder;
  }

  /**
   * Returns the Basis Universal transcoder used for supercompressed KTX2 files.
   *
   * @return The transcoder, or {@code null} when the platform has none.
   */
  @Nullable
  public FlixelBasisTranscoder getBasisTranscoder() {
    return basisTranscoder;
  }

  /**
   * Sets the Basis Universal transcoder used for supercompressed KTX2 files.
   *
   * <p>A platform that ships the native transcoder installs it here once, before any asset loads. Without one,
   * KTX2 files in a GPU format still load, but Basis Universal files are rejected.
   *
   * @param basisTranscoder The transcoder, or {@code null} for none.
   */
  public void setBasisTranscoder(@Nullable FlixelBasisTranscoder basisTranscoder) {
    this.basisTranscoder = basisTranscoder;
  }

  /**
   * Returns whether the once-a-second statistics log is on ({@code -Dflixel.render.stats=log}).
   *
   * @return {@code true} when stats logging is enabled.
   */
  public boolean isStatsEnabled() {
    return statsEnabled;
  }

  /**
   * Turns the once-a-second statistics log on or off.
   *
   * @param statsEnabled Whether to log.
   */
  public void setStatsEnabled(boolean statsEnabled) {
    this.statsEnabled = statsEnabled;
  }

  /**
   * Returns whether a set render resolution also applies outside fullscreen.
   *
   * @return {@code true} if the scene is always drawn at the render resolution.
   * @see #setWindowedRenderResolution(boolean)
   */
  public boolean isWindowedRenderResolution() {
    return windowedRenderResolution;
  }

  /**
   * Makes a set render resolution apply outside fullscreen too.
   *
   * <p>By default a render resolution only takes effect in fullscreen: in a window, the window itself is resized to
   * that resolution instead. A platform whose window the game cannot resize (such as a browser canvas, which the
   * page sizes) turns this on, so the scene is drawn at the render resolution and stretched to fit, like a
   * fullscreen monitor.
   *
   * @param windowedRenderResolution Whether a render resolution always applies.
   */
  public void setWindowedRenderResolution(boolean windowedRenderResolution) {
    this.windowedRenderResolution = windowedRenderResolution;
  }

  /** Logs the frame statistics once per second when {@code flixel.render.stats} is on. */
  private static final class FlixelStatsLog {

    private long nextLog;

    @SuppressWarnings("DefaultLocale")
    void tick(long now, FlixelRenderStats stats, FlixelGraphicsApi api) {
      if (now < nextLog) {
        return;
      }
      nextLog = now + 1_000_000_000L;
      LOG.debug("{}: cpu {} ms, present {} ms, {} draws, {} triangles, {} passes, {} submits, vertex ring {} KB,"
          + " uniform ring {} KB, {} pipelines.", api, String.format("%.2f", stats.cpuMs),
          String.format("%.2f", stats.presentMs), stats.draws, stats.triangles, stats.passes, stats.submits,
          stats.vertexBytes / 1024, stats.uniformBytes / 1024, stats.pipelines);
    }
  }
}
