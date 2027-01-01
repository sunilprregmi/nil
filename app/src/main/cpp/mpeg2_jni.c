#include <jni.h>
#include <android/native_window_jni.h>
#include <inttypes.h>
#include <stdlib.h>
#include <string.h>
#include "mpeg2.h"

typedef struct {
  mpeg2dec_t *dec;
  uint8_t *frame; /* tightly packed I420 */
  int w, h, cw, ch;
  int64_t time;
} Nil;

/* Blends each line with the next one to hide interlacing. */
static void copy_plane(uint8_t *dst, const uint8_t *src, int w, int h, int blend) {
  for (int y = 0; y < h; y++, dst += w, src += w) {
    if (blend && y + 1 < h) for (int x = 0; x < w; x++) dst[x] = (src[x] + src[x + w] + 1) >> 1;
    else memcpy(dst, src, w);
  }
}

#define FN(name) Java_np_com_sunilpr_nil_player_Mpeg2Decoder_##name

JNIEXPORT jlong JNICALL FN(create)(JNIEnv *env, jobject o) {
  Nil *n = calloc(1, sizeof(Nil));
  if (n) n->dec = mpeg2_init();
  if (n && !n->dec) { free(n); n = NULL; }
  return (jlong)(intptr_t)n;
}

/* Feeds one access unit. Returns true when a picture is ready. */
JNIEXPORT jboolean JNICALL FN(decode)(JNIEnv *env, jobject o, jlong handle, jobject data, jint size, jlong timeUs, jintArray out) {
  Nil *n = (Nil *)(intptr_t)handle;
  uint8_t *in = (*env)->GetDirectBufferAddress(env, data);
  int ready = 0;
  if (!in) return 0;
  mpeg2_tag_picture(n->dec, (uint32_t)timeUs, (uint32_t)((uint64_t)timeUs >> 32));
  mpeg2_buffer(n->dec, in, in + size);
  const mpeg2_info_t *info = mpeg2_info(n->dec);
  for (;;) {
    mpeg2_state_t state = mpeg2_parse(n->dec);
    if (state == STATE_BUFFER) break;
    if ((state != STATE_SLICE && state != STATE_END && state != STATE_INVALID_END) || !info->display_fbuf) continue;
    const mpeg2_sequence_t *s = info->sequence;
    const mpeg2_picture_t *p = info->display_picture;
    if (!s || !p || s->width > 1920 || s->height > 1152) continue;
    int w = s->width, h = s->height, cw = s->chroma_width, ch = s->chroma_height;
    if (ch * 2 != h) continue; /* 4:2:0 only */
    if (w != n->w || h != n->h) {
      free(n->frame);
      n->frame = malloc(w * h + 2 * cw * ch);
      n->w = n->frame ? w : 0; n->h = h; n->cw = cw; n->ch = ch;
    }
    if (!n->frame) continue;
    int blend = !(p->flags & PIC_FLAG_PROGRESSIVE_FRAME);
    copy_plane(n->frame, info->display_fbuf->buf[0], w, h, blend);
    copy_plane(n->frame + w * h, info->display_fbuf->buf[1], cw, ch, 0);
    copy_plane(n->frame + w * h + cw * ch, info->display_fbuf->buf[2], cw, ch, 0);
    n->time = (p->flags & PIC_FLAG_TAGS) ? (int64_t)(((uint64_t)p->tag2 << 32) | p->tag) : timeUs;
    jint dims[5] = {(jint)s->picture_width, (jint)s->picture_height, w, cw, h};
    (*env)->SetIntArrayRegion(env, out, 0, 5, dims);
    ready = 1;
  }
  return ready;
}

JNIEXPORT jlong JNICALL FN(copy)(JNIEnv *env, jobject o, jlong handle, jobject y, jobject u, jobject v, jint width, jint height) {
  Nil *n = (Nil *)(intptr_t)handle;
  uint8_t *dy = (*env)->GetDirectBufferAddress(env, y), *du = (*env)->GetDirectBufferAddress(env, u), *dv = (*env)->GetDirectBufferAddress(env, v);
  if (dy && du && dv && n->frame) {
    memcpy(dy, n->frame, (size_t)n->w * height);
    memcpy(du, n->frame + n->w * n->h, (size_t)n->cw * ((height + 1) / 2));
    memcpy(dv, n->frame + n->w * n->h + n->cw * n->ch, (size_t)n->cw * ((height + 1) / 2));
  }
  return n->time;
}

JNIEXPORT void JNICALL FN(reset)(JNIEnv *env, jobject o, jlong handle) {
  mpeg2_reset(((Nil *)(intptr_t)handle)->dec, 1);
}

JNIEXPORT void JNICALL FN(close)(JNIEnv *env, jobject o, jlong handle) {
  Nil *n = (Nil *)(intptr_t)handle;
  mpeg2_close(n->dec);
  free(n->frame);
  free(n);
}

JNIEXPORT void JNICALL FN(show)(JNIEnv *env, jobject o, jobject surface, jobject y, jobject u, jobject v, jint width, jint height, jint yStride, jint cStride) {
  ANativeWindow *window = ANativeWindow_fromSurface(env, surface);
  if (!window) return;
  ANativeWindow_Buffer b;
  ANativeWindow_setBuffersGeometry(window, width, height, 0x32315659 /* YV12 */);
  if (ANativeWindow_lock(window, &b, NULL) == 0) {
    const uint8_t *sy = (*env)->GetDirectBufferAddress(env, y);
    const uint8_t *su = (*env)->GetDirectBufferAddress(env, u);
    const uint8_t *sv = (*env)->GetDirectBufferAddress(env, v);
    int cStrideOut = ((b.stride / 2) + 15) & ~15;
    uint8_t *dy = b.bits, *dv = dy + b.stride * b.height, *du = dv + cStrideOut * (b.height / 2);
    int rows = height < b.height ? height : b.height, cols = width < b.stride ? width : b.stride;
    for (int i = 0; i < rows; i++) memcpy(dy + i * b.stride, sy + i * yStride, cols);
    for (int i = 0; i < rows / 2; i++) {
      memcpy(du + i * cStrideOut, su + i * cStride, cols / 2);
      memcpy(dv + i * cStrideOut, sv + i * cStride, cols / 2);
    }
    ANativeWindow_unlockAndPost(window);
  }
  ANativeWindow_release(window);
}
