#pragma once
#include <cstdarg>
#include <cstdio>
#define ANDROID_LOG_INFO 4
#define ANDROID_LOG_ERROR 6
inline int __android_log_print(int, const char*, const char* format, ...) {
    va_list args;
    va_start(args, format);
    const int count = vfprintf(stderr, format, args);
    va_end(args);
    fputc('\n', stderr);
    return count;
}
