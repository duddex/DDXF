cmake_minimum_required(VERSION 3.22.1)
project(ddxf LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

# The same source has to give the same library on every computer, so that F-Droid can check the
# published APK: no compiler name here, no build ID below.
add_compile_options(-fno-ident)

if(NOT EXISTS ${OBXF_DIR}/libs/simde/simde/x86/sse4.2.h)
    message(FATAL_ERROR "OB-Xf or its submodules are missing at '${OBXF_DIR}', see Building in README.md")
endif()

# Two OB-Xf headers mix what the engine needs with desktop plugin classes. Take just the
# needed part, so it can't drift from the engine.
function(extract SOURCE BEGIN END OUTPUT TAIL)
    set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS ${OBXF_DIR}/${SOURCE})
    file(READ ${OBXF_DIR}/${SOURCE} TEXT)
    string(FIND "${TEXT}" "${BEGIN}" FIRST)
    string(FIND "${TEXT}" "${END}" LAST)
    if(FIRST EQUAL -1 OR LAST LESS FIRST)
        message(FATAL_ERROR "OB-Xf's ${SOURCE} has changed, can't extract ${OUTPUT}")
    endif()
    math(EXPR LENGTH "${LAST} - ${FIRST}")
    string(SUBSTRING "${TEXT}" ${FIRST} ${LENGTH} PART)
    file(CONFIGURE OUTPUT ${CMAKE_BINARY_DIR}/generated/${OUTPUT} CONTENT "@PART@${TAIL}\n" @ONLY)
endfunction()

extract(src/parameter/ParameterCoordinator.h "namespace obxf\n{" "} // namespace obxf\n" HandlerMap.inc "}")
extract(src/parameter/SynthParam.h "#ifndef OBXF_SRC_PARAMETER_SYNTHPARAM_H" "struct ObxfParameterFloat" SynthParam.h "#endif")

add_library(engine STATIC PatchFile.cpp FilterType.cpp SoundControls.cpp XmlReader.cpp)
target_include_directories(engine PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}
    shim # stands in for MTS-ESP and the few JUCE helpers the engine headers use
    ${CMAKE_BINARY_DIR}/generated)
target_include_directories(engine SYSTEM PUBLIC
    ${OBXF_DIR}/src
    ${OBXF_DIR}/src/engine
    ${OBXF_DIR}/src/core
    ${OBXF_DIR}/src/parameter
    ${OBXF_DIR}/libs/simde
    ${OBXF_DIR}/libs/fmt/include
    ${OBXF_DIR}/libs/sst/sst-basic-blocks/include
    ${OBXF_DIR}/libs/sst/sst-cpputils/include)
target_compile_definitions(engine PUBLIC NDEBUG=1 FMT_HEADER_ONLY=1)
target_compile_options(engine PUBLIC -O3 -ffunction-sections -fdata-sections -fvisibility=hidden)

find_package(oboe REQUIRED CONFIG)

add_library(ddxf SHARED Synth.cpp jni.cpp)
target_compile_options(ddxf PRIVATE -Wall -Wextra)
target_link_libraries(ddxf PRIVATE engine oboe::oboe android log)
target_link_options(ddxf PRIVATE -Wl,--build-id=none -Wl,--no-undefined -Wl,--gc-sections -Wl,--exclude-libs,ALL)
