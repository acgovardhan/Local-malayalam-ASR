cmake_minimum_required(VERSION 3.22.1)
project("malayalamasr")

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(GGML_METAL        OFF CACHE BOOL "" FORCE)
set(GGML_CUDA         OFF CACHE BOOL "" FORCE)
set(GGML_OPENCL       OFF CACHE BOOL "" FORCE)
set(GGML_VULKAN       OFF CACHE BOOL "" FORCE)
set(GGML_BLAS         OFF CACHE BOOL "" FORCE)
set(WHISPER_SDL2      OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)

set(WHISPER_SRC ${CMAKE_SOURCE_DIR}/whisper_src)

# ── ggml core sources ─────────────────────────────────────────────────────────
file(GLOB GGML_SOURCES
        ${WHISPER_SRC}/ggml/src/ggml.c
        ${WHISPER_SRC}/ggml/src/ggml-alloc.c
        ${WHISPER_SRC}/ggml/src/ggml-backend.cpp
        ${WHISPER_SRC}/ggml/src/ggml-backend-reg.cpp
        ${WHISPER_SRC}/ggml/src/ggml-quants.c
        ${WHISPER_SRC}/ggml/src/ggml-threading.cpp
        ${WHISPER_SRC}/ggml/src/ggml-opt.cpp
)

# ── ggml-cpu sources (exclude AMX — Intel only, not on ARM) ──────────────────
if(EXISTS ${WHISPER_SRC}/ggml/src/ggml-cpu)
    file(GLOB GGML_CPU_SOURCES
            ${WHISPER_SRC}/ggml/src/ggml-cpu/*.c
            ${WHISPER_SRC}/ggml/src/ggml-cpu/*.cpp
    )
    list(FILTER GGML_CPU_SOURCES EXCLUDE REGEX ".*amx.*")
    list(APPEND GGML_SOURCES ${GGML_CPU_SOURCES})
elseif(EXISTS ${WHISPER_SRC}/ggml/src/ggml-cpu.c)
    list(APPEND GGML_SOURCES ${WHISPER_SRC}/ggml/src/ggml-cpu.c)
endif()

add_library(ggml STATIC ${GGML_SOURCES})

target_include_directories(ggml PUBLIC
        ${WHISPER_SRC}/ggml/include
        ${WHISPER_SRC}/ggml/src
        ${WHISPER_SRC}/ggml/src/ggml-cpu
)

target_compile_definitions(ggml PRIVATE GGML_USE_CPU _GNU_SOURCE)

# ── KEY FIX: use -fno-finite-math-only instead of -ffast-math ────────────────
target_compile_options(ggml PRIVATE -O3 -fno-finite-math-only)

# ── whisper library ───────────────────────────────────────────────────────────
add_library(whisper_lib STATIC
        ${WHISPER_SRC}/src/whisper.cpp
)

target_include_directories(whisper_lib PUBLIC
        ${WHISPER_SRC}/include
        ${WHISPER_SRC}/ggml/include
        ${WHISPER_SRC}/ggml/src
        ${WHISPER_SRC}/ggml/src/ggml-cpu
)

target_compile_options(whisper_lib PRIVATE -O3 -fno-finite-math-only)
target_link_libraries(whisper_lib ggml)

# ── JNI bridge ────────────────────────────────────────────────────────────────
add_library(whisper_jni SHARED
        whisper_jni.cpp
)

target_include_directories(whisper_jni PRIVATE
        ${WHISPER_SRC}/include
        ${WHISPER_SRC}/ggml/include
        ${WHISPER_SRC}/ggml/src/ggml-cpu
)

target_link_libraries(whisper_jni
        whisper_lib
        ggml
        android
        log
)