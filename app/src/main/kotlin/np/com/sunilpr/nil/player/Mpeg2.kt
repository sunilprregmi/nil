@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package np.com.sunilpr.nil.player

import android.content.Context
import android.os.Handler
import android.view.Surface
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.decoder.CryptoConfig
import androidx.media3.decoder.DecoderException
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.decoder.SimpleDecoder
import androidx.media3.decoder.VideoDecoderOutputBuffer
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.DecoderVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

/** Adds libmpeg2 after the phone's decoders, so it is only used when none can play MPEG-2. */
class Mpeg2RenderersFactory(context: Context) : DefaultRenderersFactory(context) {
  override fun buildVideoRenderers(
    context: Context, extensionRendererMode: Int, mediaCodecSelector: MediaCodecSelector,
    enableDecoderFallback: Boolean, eventHandler: Handler, eventListener: VideoRendererEventListener,
    allowedVideoJoiningTimeMs: Long, out: ArrayList<Renderer>,
  ) {
    super.buildVideoRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener, allowedVideoJoiningTimeMs, out)
    out.add(Mpeg2Renderer(allowedVideoJoiningTimeMs, eventHandler, eventListener))
  }
}

private class Mpeg2Renderer(joiningMs: Long, handler: Handler, listener: VideoRendererEventListener) :
  DecoderVideoRenderer(joiningMs, handler, listener, 50) {
  private var decoder: Mpeg2Decoder? = null

  override fun getName() = "libmpeg2"

  override fun supportsFormat(format: Format): Int = RendererCapabilities.create(
    when {
      format.sampleMimeType != MimeTypes.VIDEO_MPEG2 -> C.FORMAT_UNSUPPORTED_TYPE
      format.cryptoType != C.CRYPTO_TYPE_NONE -> C.FORMAT_UNSUPPORTED_DRM
      else -> C.FORMAT_HANDLED
    },
  )

  override fun createDecoder(format: Format, cryptoConfig: CryptoConfig?) =
    Mpeg2Decoder(format.initializationData).also { decoder = it }

  override fun renderOutputBufferToSurface(outputBuffer: VideoDecoderOutputBuffer, surface: Surface) {
    val planes = outputBuffer.yuvPlanes
    val strides = outputBuffer.yuvStrides
    val y = planes?.get(0); val u = planes?.get(1); val v = planes?.get(2)
    if (y != null && u != null && v != null && strides != null) {
      decoder?.show(surface, y.slice(), u.slice(), v.slice(), outputBuffer.width, outputBuffer.height, strides[0], strides[1])
    }
    outputBuffer.release()
  }

  override fun setDecoderOutputMode(outputMode: Int) { decoder?.outputMode = outputMode }

  override fun canReuseDecoder(decoderName: String, oldFormat: Format, newFormat: Format) =
    DecoderReuseEvaluation(decoderName, oldFormat, newFormat, DecoderReuseEvaluation.REUSE_RESULT_NO, DecoderReuseEvaluation.DISCARD_REASON_APP_OVERRIDE)
}

class Mpeg2Decoder(private val headers: List<ByteArray>) :
  SimpleDecoder<DecoderInputBuffer, VideoDecoderOutputBuffer, DecoderException>(arrayOfNulls(8), arrayOfNulls(8)) {
  @Volatile var outputMode = C.VIDEO_OUTPUT_MODE_NONE
  private var handle = 0L
  private var needsHeaders = true
  private val dims = IntArray(5)
  init {
    System.loadLibrary("nilmpeg2")
    handle = create()
    check(handle != 0L)
    setInitialInputBufferSize(1 shl 20)
  }

  override fun getName() = "libmpeg2"
  override fun createInputBuffer() = DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_DIRECT)
  override fun createOutputBuffer() = VideoDecoderOutputBuffer { releaseOutputBuffer(it) }
  override fun createUnexpectedDecodeException(error: Throwable) = DecoderException("MPEG-2 decode failed", error)

  override fun decode(inputBuffer: DecoderInputBuffer, outputBuffer: VideoDecoderOutputBuffer, reset: Boolean): DecoderException? {
    if (reset) { reset(handle); needsHeaders = true }
    if (needsHeaders) {
      for (header in headers) {
        val direct = java.nio.ByteBuffer.allocateDirect(header.size).put(header)
        decode(handle, direct, header.size, 0L, dims)
      }
      needsHeaders = false
    }
    val data = inputBuffer.data ?: return null
    outputBuffer.init(inputBuffer.timeUs, outputMode, null)
    if (!decode(handle, data, data.limit(), inputBuffer.timeUs, dims)) {
      outputBuffer.shouldBeSkipped = true
      return null
    }
    val (width, height, stride, chromaStride) = dims
    if (!outputBuffer.initForYuvFrame(width, height, stride, chromaStride, VideoDecoderOutputBuffer.COLORSPACE_UNKNOWN)) {
      return DecoderException("Out of memory for MPEG-2 frame")
    }
    val planes = outputBuffer.yuvPlanes!!
    // The planes are slices of one buffer; slice() keeps their native start addresses right.
    outputBuffer.timeUs = copy(handle, planes[0]!!.slice(), planes[1]!!.slice(), planes[2]!!.slice(), width, height)
    return null
  }

  override fun release() {
    super.release()
    close(handle)
  }

  /** Draws one frame as YV12, which the display scales and converts. */
  external fun show(surface: Surface, y: java.nio.ByteBuffer, u: java.nio.ByteBuffer, v: java.nio.ByteBuffer, width: Int, height: Int, yStride: Int, cStride: Int)
  private external fun create(): Long
  private external fun decode(handle: Long, data: java.nio.ByteBuffer, size: Int, timeUs: Long, dims: IntArray): Boolean
  private external fun copy(handle: Long, y: java.nio.ByteBuffer, u: java.nio.ByteBuffer, v: java.nio.ByteBuffer, width: Int, height: Int): Long
  private external fun reset(handle: Long)
  private external fun close(handle: Long)
}
