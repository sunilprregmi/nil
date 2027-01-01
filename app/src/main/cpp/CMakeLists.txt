cmake_minimum_required(VERSION 3.22)
project(nilmpeg2 C)
add_library(nilmpeg2 SHARED mpeg2_jni.c
  libmpeg2/alloc.c libmpeg2/cpu_accel.c libmpeg2/cpu_state.c libmpeg2/decode.c
  libmpeg2/header.c libmpeg2/idct.c libmpeg2/motion_comp.c libmpeg2/slice.c)
target_include_directories(nilmpeg2 PRIVATE libmpeg2)
target_compile_options(nilmpeg2 PRIVATE -O3)
target_link_options(nilmpeg2 PRIVATE "-Wl,-z,max-page-size=16384")
target_link_libraries(nilmpeg2 android)
