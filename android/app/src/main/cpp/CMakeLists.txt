cmake_minimum_required(VERSION 3.22)
project(nodebridge CXX)
set(CMAKE_CXX_STANDARD 17)

add_library(node SHARED IMPORTED)
set_target_properties(node PROPERTIES IMPORTED_LOCATION ${NODE_DIR}/bin/${ANDROID_ABI}/libnode.so)

add_library(nodebridge SHARED bridge.cpp)
target_include_directories(nodebridge PRIVATE ${NODE_DIR}/include/node)
find_library(log-lib log)
target_link_libraries(nodebridge node ${log-lib})
