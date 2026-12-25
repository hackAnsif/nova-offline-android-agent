cmake_minimum_required(VERSION 3.22.1)
project(nova_llama LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Optional: point -DLLAMA_CPP_DIR=/path/to/llama.cpp to enable real GGUF inference.
# When llama.cpp source is not bundled locally, the JNI library still builds in
# bridge-stub mode so Android builds never fail silently.
if(DEFINED LLAMA_CPP_DIR AND EXISTS "${LLAMA_CPP_DIR}/CMakeLists.txt")
    message(STATUS "Building ANDROGENT nova_llama with llama.cpp at ${LLAMA_CPP_DIR}")
    set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
    add_subdirectory(${LLAMA_CPP_DIR} ${CMAKE_BINARY_DIR}/llama_cpp_build)
    add_compile_definitions(NOVA_HAS_LLAMA_CPP=1)
else()
    message(WARNING "LLAMA_CPP_DIR not provided; building nova_llama JNI bridge in metadata-only mode.")
endif()

add_library(nova_llama SHARED
    nova_llama_jni.cpp
)

find_library(log-lib log)

if(DEFINED LLAMA_CPP_DIR AND EXISTS "${LLAMA_CPP_DIR}/CMakeLists.txt")
    target_include_directories(nova_llama PRIVATE ${LLAMA_CPP_DIR}/include ${LLAMA_CPP_DIR}/ggml/include)
    target_link_libraries(nova_llama llama ${log-lib})
else()
    target_link_libraries(nova_llama ${log-lib})
endif()
