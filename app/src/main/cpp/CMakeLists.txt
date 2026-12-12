cmake_minimum_required(VERSION 3.22.1)
project("serenetype_whisper" LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(SERENETYPE_FETCH_WHISPER "Fetch whisper.cpp if not bundled locally" ON)

set(WHISPER_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/whisper.cpp")

if(NOT EXISTS "${WHISPER_DIR}/CMakeLists.txt" AND SERENETYPE_FETCH_WHISPER)
    include(FetchContent)
    set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
    set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
    set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
    set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
    FetchContent_Declare(
        whisper_cpp
        GIT_REPOSITORY https://github.com/ggerganov/whisper.cpp.git
        GIT_TAG v1.7.4
        GIT_SHALLOW TRUE
    )
    FetchContent_MakeAvailable(whisper_cpp)
    set(WHISPER_FOUND TRUE)
elseif(EXISTS "${WHISPER_DIR}/CMakeLists.txt")
    set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
    set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
    set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
    set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
    add_subdirectory("${WHISPER_DIR}" "${CMAKE_CURRENT_BINARY_DIR}/whisper_build")
    set(WHISPER_FOUND TRUE)
else()
    set(WHISPER_FOUND FALSE)
endif()

add_library(serenetype_whisper SHARED whisper_jni.cpp)

target_compile_options(serenetype_whisper PRIVATE
    -Os
    -fvisibility=hidden
    -ffunction-sections
    -fdata-sections
)

target_link_options(serenetype_whisper PRIVATE
    -Wl,--gc-sections
    -Wl,--strip-all
)

find_library(log-lib log)

if(WHISPER_FOUND)
    target_compile_definitions(serenetype_whisper PRIVATE HAVE_WHISPER_CPP=1)
    target_link_libraries(serenetype_whisper PRIVATE whisper ${log-lib})
else()
    target_link_libraries(serenetype_whisper PRIVATE ${log-lib})
endif()
