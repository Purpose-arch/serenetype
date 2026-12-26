cmake_minimum_required(VERSION 3.22.1)
project(serenetype_whisper LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(WHISPER_CPP_DIR "${CMAKE_CURRENT_SOURCE_DIR}/whisper.cpp" CACHE PATH "Optional path to whisper.cpp source tree")

add_library(serenetype_whisper SHARED whisper_jni.cpp)

target_link_libraries(serenetype_whisper PRIVATE log)

if(EXISTS "${WHISPER_CPP_DIR}/CMakeLists.txt" AND EXISTS "${WHISPER_CPP_DIR}/include/whisper.h")
    set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
    set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
    set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
    add_subdirectory("${WHISPER_CPP_DIR}" "${CMAKE_CURRENT_BINARY_DIR}/whisper_build")
    target_compile_definitions(serenetype_whisper PRIVATE HAVE_WHISPER_CPP=1)
    target_include_directories(serenetype_whisper PRIVATE "${WHISPER_CPP_DIR}/include")
    target_link_libraries(serenetype_whisper PRIVATE whisper)
    message(STATUS "Building serenetype_whisper with whisper.cpp from ${WHISPER_CPP_DIR}")
else()
    message(STATUS "whisper.cpp not found at ${WHISPER_CPP_DIR}; building native VAD library without ASR backend")
endif()
