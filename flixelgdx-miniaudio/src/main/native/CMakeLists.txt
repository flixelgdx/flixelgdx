# CMakeLists.txt - flixelgdx-miniaudio native build
#
# Builds flixel_miniaudio as a reusable STATIC library with POSITION_INDEPENDENT_CODE ON.
# Another CMake project can link this static target into its own shared library:
#
#   add_subdirectory(path/to/flixelgdx-miniaudio/src/main/native miniaudio_build)
#   target_link_libraries(my_lib PRIVATE flixel_miniaudio)
#
# To build a standalone shared library (output: libflixel_miniaudio.so etc.), pass
# -DFLIXEL_MINIAUDIO_BUILD_SHARED=ON to cmake.
#
# The library exports the plain C API in flixel_miniaudio.h, which desktop calls through Java's
# foreign function API. FLIXEL_MINIAUDIO_JNI adds the JNI shim in flixel_miniaudio_jni.c for
# platforms without that API; it is on by default only for Android, and only then are JNI
# headers needed.
#
# Dependencies are fetched automatically via CMake FetchContent; cmake 3.21+ and a C compiler
# are the only build requirements.
cmake_minimum_required(VERSION 3.21)
project(flixel_miniaudio C)

include(FetchContent)
include(${CMAKE_CURRENT_LIST_DIR}/deps.cmake)

# --- Fetch miniaudio ----------------------------------------------------------

FetchContent_Declare(
  miniaudio
  URL      ${FLIXEL_MINIAUDIO_URL}
  URL_HASH SHA256=${FLIXEL_MINIAUDIO_SHA256}
  # Only the sources are needed. Pointing at a folder without a CMakeLists.txt stops
  # FetchContent_MakeAvailable() from configuring miniaudio's own examples and extras.
  SOURCE_SUBDIR flixel-sources-only
)
FetchContent_MakeAvailable(miniaudio)

# miniaudio.h lives at the root of the archive; stb_vorbis.c is under extras/.
set(MINIAUDIO_INCLUDE_DIR    ${miniaudio_SOURCE_DIR})
set(MINIAUDIO_EXTRAS_DIR     ${miniaudio_SOURCE_DIR}/extras)

# --- Sources and JNI headers ---------------------------------------------------

if(ANDROID)
  set(FLIXEL_MINIAUDIO_JNI_DEFAULT ON)
else()
  set(FLIXEL_MINIAUDIO_JNI_DEFAULT OFF)
endif()
option(FLIXEL_MINIAUDIO_JNI "Compile the JNI shim next to the plain C API" ${FLIXEL_MINIAUDIO_JNI_DEFAULT})

set(FLIXEL_MINIAUDIO_SOURCES ${CMAKE_CURRENT_LIST_DIR}/flixel_miniaudio.c)
if(FLIXEL_MINIAUDIO_JNI)
  list(APPEND FLIXEL_MINIAUDIO_SOURCES ${CMAKE_CURRENT_LIST_DIR}/flixel_miniaudio_jni.c)
  # The NDK sysroot already ships jni.h, so only a JNI build outside Android needs a JDK.
  if(NOT ANDROID)
    find_package(JNI REQUIRED)
  endif()
endif()

# --- Static library (primary reusable target) ---------------------------------

add_library(flixel_miniaudio STATIC ${FLIXEL_MINIAUDIO_SOURCES})
set_target_properties(flixel_miniaudio PROPERTIES POSITION_INDEPENDENT_CODE ON)

target_include_directories(flixel_miniaudio PUBLIC
  ${CMAKE_CURRENT_LIST_DIR}
  ${MINIAUDIO_INCLUDE_DIR}
  ${MINIAUDIO_EXTRAS_DIR}
  ${JNI_INCLUDE_DIRS}
)

# Platform link requirements expected by miniaudio.
if(WIN32)
  target_link_libraries(flixel_miniaudio PUBLIC ole32 winmm)
elseif(APPLE)
  target_link_libraries(flixel_miniaudio PUBLIC
    "-framework CoreAudio"
    "-framework AudioToolbox"
    "-framework AudioUnit"
    "-framework CoreServices"
  )
else()
  # Linux / Android
  target_link_libraries(flixel_miniaudio PUBLIC m)
  if(NOT ANDROID)
    target_link_libraries(flixel_miniaudio PUBLIC pthread dl)
  endif()
endif()

# --- Optional standalone shared library (for desktop and Android) -------------

option(FLIXEL_MINIAUDIO_BUILD_SHARED "Build a standalone shared library (desktop and Android)" OFF)

if(FLIXEL_MINIAUDIO_BUILD_SHARED)
  add_library(flixel_miniaudio_shared SHARED ${FLIXEL_MINIAUDIO_SOURCES})
  target_include_directories(flixel_miniaudio_shared PRIVATE
    ${CMAKE_CURRENT_LIST_DIR}
    ${MINIAUDIO_INCLUDE_DIR}
    ${MINIAUDIO_EXTRAS_DIR}
    ${JNI_INCLUDE_DIRS}
  )
  if(WIN32)
    # Static CRT so the DLL has no MSVC/MinGW runtime dependency.
    set_target_properties(flixel_miniaudio_shared PROPERTIES
      MSVC_RUNTIME_LIBRARY "MultiThreaded"
    )
    if(MINGW)
      target_link_options(flixel_miniaudio_shared PRIVATE -static-libgcc)
    endif()
    target_link_libraries(flixel_miniaudio_shared PRIVATE ole32 winmm)
    set_target_properties(flixel_miniaudio_shared PROPERTIES OUTPUT_NAME "flixel_miniaudio")
  elseif(APPLE)
    target_link_libraries(flixel_miniaudio_shared PRIVATE
      "-framework CoreAudio"
      "-framework AudioToolbox"
      "-framework AudioUnit"
      "-framework CoreServices"
    )
    set_target_properties(flixel_miniaudio_shared PROPERTIES OUTPUT_NAME "flixel_miniaudio")
  elseif(ANDROID)
    # Threads live in Android's libc, so there is no separate pthread library to link.
    target_link_libraries(flixel_miniaudio_shared PRIVATE m dl log)
    set_target_properties(flixel_miniaudio_shared PROPERTIES OUTPUT_NAME "flixel_miniaudio")
  else()
    target_link_libraries(flixel_miniaudio_shared PRIVATE m pthread dl)
    set_target_properties(flixel_miniaudio_shared PROPERTIES OUTPUT_NAME "flixel_miniaudio")
  endif()
endif()
