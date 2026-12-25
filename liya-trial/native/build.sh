set -euo pipefail
cd liya-trial/native
repo=https://github.com/ggml-org/llama.cpp.git
ref=$(git ls-remote --tags "$repo" 'refs/tags/b65??' | grep -E '/b65[0-9]{2}$' | sort -k2 | tail -1 | cut -f1)
git init -q llama.cpp
git -C llama.cpp fetch --depth=1 "$repo" "$ref"
git -C llama.cpp checkout -q FETCH_HEAD
echo "$ref" > ref.txt
for abi in arm64-v8a x86_64; do
  cmake -S . -B "out-$abi" -G Ninja -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" -DANDROID_ABI="$abi" -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release -DCMAKE_CXX_FLAGS_RELEASE='-O2 -DNDEBUG' -DGGML_NATIVE=OFF -DGGML_OPENMP=OFF -DGGML_LLAMAFILE=OFF -DGGML_CPU_KLEIDIAI=OFF -DGGML_BACKEND_DL=OFF -DLLAMA_BUILD_COMMON=OFF -DLLAMA_BUILD_EXAMPLES=OFF -DLLAMA_BUILD_TOOLS=OFF -DLLAMA_BUILD_TESTS=OFF -DLLAMA_CURL=OFF -DBUILD_SHARED_LIBS=OFF -DGGML_AVX=OFF -DGGML_AVX2=OFF -DGGML_FMA=OFF -DGGML_F16C=OFF
  cmake --build "out-$abi" --target liya -j4
  mkdir -p "libs/$abi"
  cp "out-$abi/libliya.so" "libs/$abi/"
  "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" --strip-unneeded "libs/$abi/libliya.so"
done
cp llama.cpp/LICENSE libs/LICENSE-llama.txt
cp ref.txt libs/
