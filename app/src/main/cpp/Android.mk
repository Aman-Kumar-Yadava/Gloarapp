LOCAL_PATH := $(call my-dir)

include $(CLEAR_VARS)

LOCAL_MODULE := ariyan_shield
LOCAL_SRC_FILES := ariyan_shield.cpp

LOCAL_CPPFLAGS := \
    -std=c++17 \
    -O3 \
    -fvisibility=hidden \
    -fvisibility-inlines-hidden \
    -ffunction-sections \
    -fdata-sections \
    -fno-rtti \
    -fno-exceptions

LOCAL_LDFLAGS := \
    -Wl,--gc-sections \
    -Wl,--exclude-libs,ALL \
    -Wl,-s

LOCAL_LDLIBS := -llog

include $(BUILD_SHARED_LIBRARY)
