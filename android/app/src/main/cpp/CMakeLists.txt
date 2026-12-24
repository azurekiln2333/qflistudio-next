cmake_minimum_required(VERSION 3.22.1)
project(qfli_snapshot_descriptors LANGUAGES CXX)

add_library(qfli_snapshot_descriptors SHARED toolchain_snapshot_jni.cpp)
target_compile_features(qfli_snapshot_descriptors PRIVATE cxx_std_17)
target_compile_options(qfli_snapshot_descriptors PRIVATE
    -Wall -Wextra -Werror -fvisibility=hidden -fstack-protector-strong)
target_link_options(qfli_snapshot_descriptors PRIVATE
    -Wl,--no-undefined -Wl,-z,relro -Wl,-z,now -Wl,-z,max-page-size=16384)

if(NOT ANDROID)
    find_package(JNI REQUIRED)
    target_include_directories(qfli_snapshot_descriptors PRIVATE ${JNI_INCLUDE_DIRS})
endif()

# Next-owned fixed PIE executable. The installed file name is libqfli_supervisor.so,
# but it is a real executable with a program entry, not a shared library.
add_executable(qfli_supervisor qfli_supervisor.cpp qfli_supervisor_protocol.cpp)
target_compile_features(qfli_supervisor PRIVATE cxx_std_17)
target_compile_options(qfli_supervisor PRIVATE
    -Wall -Wextra -Werror -fstack-protector-strong)
target_link_options(qfli_supervisor PRIVATE
    -pie -Wl,--no-undefined -Wl,-z,relro -Wl,-z,now -Wl,-z,max-page-size=16384)
set_target_properties(qfli_supervisor PROPERTIES OUTPUT_NAME "qfli_supervisor")
