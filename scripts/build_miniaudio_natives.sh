#!/usr/bin/env bash
#
# Builds the miniaudio native library for the host desktop platform and drops the result into
# the desktop module's bundled-native resources. Run from the repository root:
#
#   ./scripts/build_miniaudio_natives.sh
#
# The "Build miniaudio natives" GitHub Actions workflow runs this script once per desktop target.
# Set FLIXEL_NATIVES_TARGET to one of linux-x86_64, linux-arm64, windows-x86_64, windows-arm64 or
# macos to choose the output folder yourself instead of detecting it from the host. On Windows, set
# CMAKE_GENERATOR_PLATFORM (x64 or ARM64) as well, so the Visual Studio generator builds for the
# same CPU.
#
# Requirements:
#   - cmake 3.21+ on PATH.
#   - A C compiler for the target platform (gcc, clang, or MSVC via cmake's generator).
#
# Dependency versions, download URLs, and SHA-256 hashes are pinned in:
#   flixelgdx-miniaudio/src/main/native/deps.cmake
# That file is the single source of truth; this script delegates to cmake so values are
# never duplicated.
#
# Every produced library is committed so packaged games run with no extra setup. Only rebuild
# when a file in flixelgdx-miniaudio/src/main/native changes.
set -euo pipefail

NATIVE_DIR="flixelgdx-miniaudio/src/main/native"
OUT_BASE="flixelgdx-desktop/src/main/resources/org/flixelgdx/natives"
BUILD_DIR="$(mktemp -d)"
trap 'rm -rf "${BUILD_DIR}"' EXIT

if ! command -v cmake >/dev/null 2>&1; then
  echo "cmake not found; install cmake 3.21+ and re-run." >&2
  exit 1
fi

# Determine output subdirectory for this host.
OS="$(uname -s)"
ARCH="$(uname -m)"

case "${OS}" in
  Linux)
    if [ "${ARCH}" = "x86_64" ]; then
      OUT_SUBDIR="linux-x86_64"
      LIB_NAME="libflixel_miniaudio.so"
    elif [ "${ARCH}" = "aarch64" ]; then
      OUT_SUBDIR="linux-arm64"
      LIB_NAME="libflixel_miniaudio.so"
    else
      echo "Unsupported Linux arch '${ARCH}'." >&2
      exit 1
    fi
    ;;
  Darwin)
    OUT_SUBDIR="macos"
    LIB_NAME="libflixel_miniaudio.dylib"
    ;;
  MINGW*|CYGWIN*|MSYS*)
    if [ "${ARCH}" = "x86_64" ]; then
      OUT_SUBDIR="windows-x86_64"
    else
      OUT_SUBDIR="windows-arm64"
    fi
    LIB_NAME="flixel_miniaudio.dll"
    ;;
  *)
    echo "Unrecognized OS '${OS}'." >&2
    exit 1
    ;;
esac

# An explicit target wins over detection. A Windows on Arm runner can report an emulated x86_64
# shell, so the workflow names every target itself.
if [ -n "${FLIXEL_NATIVES_TARGET:-}" ]; then
  OUT_SUBDIR="${FLIXEL_NATIVES_TARGET}"
  case "${OUT_SUBDIR}" in
    linux-*) LIB_NAME="libflixel_miniaudio.so" ;;
    windows-*) LIB_NAME="flixel_miniaudio.dll" ;;
    macos) LIB_NAME="libflixel_miniaudio.dylib" ;;
    *)
      echo "Unknown FLIXEL_NATIVES_TARGET '${OUT_SUBDIR}'." >&2
      exit 1
      ;;
  esac
fi

mkdir -p "${OUT_BASE}/${OUT_SUBDIR}"

echo "Configuring cmake (target: ${OUT_SUBDIR}) ..."

CMAKE_EXTRA=()
if [ "${OS}" = "Darwin" ]; then
  # Universal binary covering both Intel and Apple Silicon.
  CMAKE_EXTRA+=("-DCMAKE_OSX_ARCHITECTURES=x86_64;arm64")
fi

cmake -S "${NATIVE_DIR}" -B "${BUILD_DIR}" \
  -DFLIXEL_MINIAUDIO_BUILD_SHARED=ON \
  -DCMAKE_BUILD_TYPE=Release \
  "${CMAKE_EXTRA[@]}"

echo "Building ..."
cmake --build "${BUILD_DIR}" --config Release

# Locate the output shared library. cmake names the target "flixel_miniaudio_shared" but sets
# OUTPUT_NAME "flixel_miniaudio", so the file is named as expected.
BUILT_LIB="$(find "${BUILD_DIR}" -name "${LIB_NAME}" | head -1)"
if [ -z "${BUILT_LIB}" ]; then
  echo "Build succeeded but '${LIB_NAME}' was not found in ${BUILD_DIR}." >&2
  exit 1
fi

cp "${BUILT_LIB}" "${OUT_BASE}/${OUT_SUBDIR}/${LIB_NAME}"
echo "Installed: ${OUT_BASE}/${OUT_SUBDIR}/${LIB_NAME}"
echo "Done."
