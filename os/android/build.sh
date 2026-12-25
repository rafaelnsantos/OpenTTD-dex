#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "$0")/../.." && pwd)"
build="${OPENTTD_BUILD_DIR:-$root/build/android}"
sdk="${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
ndk="$sdk/ndk/27.2.12479018"
mode="${1:-debug}"
case "$mode" in
    debug) gradle_task=assembleDebug ;;
    release) gradle_task=assembleRelease ;;
    *) echo "Usage: $0 [debug|release]" >&2; exit 1 ;;
esac

mkdir -p "$build/downloads" "$build/deps" "$build/assets/bundled/baseset" "$build/jni/arm64-v8a"
if [ ! -f "$build/downloads/sdl.tar.gz" ]; then
    curl -fL --retry 3 https://codeload.github.com/libsdl-org/SDL/tar.gz/refs/tags/release-3.2.28 -o "$build/downloads/sdl.tar.gz"
fi
if [ ! -f "$build/downloads/opengfx.zip" ]; then
    curl -fL --retry 3 https://cdn.openttd.org/opengfx-releases/7.1/opengfx-7.1-all.zip -o "$build/downloads/opengfx.zip"
fi
echo "5c908f07a93087037d3319bc5d820ba8df14ac98bdbdf24af9084ef460ce01b1  $build/downloads/sdl.tar.gz" | sha256sum -c -
echo "928fcf34efd0719a3560cbab6821d71ce686b6315e8825360fba87a7a94d7846  $build/downloads/opengfx.zip" | sha256sum -c -
if [ ! -d "$build/deps/SDL-release-3.2.28" ]; then
    tar -xzf "$build/downloads/sdl.tar.gz" -C "$build/deps"
fi

cmake -S "$root" -B "$build/host" -G Ninja -DOPTION_TOOLS_ONLY=ON -DCMAKE_BUILD_TYPE=Release
cmake --build "$build/host" --target tools --parallel "${BUILD_JOBS:-4}"

toolchain="$ndk/build/cmake/android.toolchain.cmake"
cmake -S "$build/deps/SDL-release-3.2.28" -B "$build/sdl" -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="$toolchain" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 \
    -DANDROID_STL=c++_shared -DCMAKE_BUILD_TYPE=Release -DCMAKE_INSTALL_PREFIX="$build/sdl-install" \
    -DSDL_TESTS=OFF -DSDL_TEST_LIBRARY=OFF
cmake --build "$build/sdl" --target install --parallel "${BUILD_JOBS:-4}"

cmake -S "$root" -B "$build/game" -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="$toolchain" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 \
    -DANDROID_STL=c++_shared -DCMAKE_BUILD_TYPE=Release -DHOST_BINARY_DIR="$build/host" \
    -DSDL3_DIR="$build/sdl-install/lib/cmake/SDL3" -DCMAKE_DISABLE_FIND_PACKAGE_CURL=ON \
    -DOPTION_INSTALL_FHS=OFF
cmake --build "$build/game" --target openttd --parallel "${BUILD_JOBS:-4}"

cp -a "$build/game/lang" "$build/game/baseset" "$build/assets/bundled/"
cp -a "$root/bin/scripts" "$build/assets/bundled/"
cp "$root/COPYING.md" "$build/deps/SDL-release-3.2.28/LICENSE.txt" "$build/assets/bundled/"
for directory in ai game; do
    if [ -d "$build/game/$directory" ]; then cp -a "$build/game/$directory" "$build/assets/bundled/"; fi
done
unzip -o -q "$build/downloads/opengfx.zip" -d "$build/assets/bundled/baseset"
cp -L "$build/game/libmain.so" "$build/sdl-install/lib/libSDL3.so" \
    "$ndk/toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/lib/aarch64-linux-android/libc++_shared.so" \
    "$build/jni/arm64-v8a/"

export SDL_SOURCE="$build/deps/SDL-release-3.2.28"
export OPENTTD_NATIVE_LIBS="$build/jni"
export OPENTTD_ASSETS="$build/assets"
"$SDL_SOURCE/android-project/gradlew" -p "$root/os/android" "$gradle_task" --no-daemon
