// Startet Node.js (nodejs-mobile) im App-Prozess. Darf nur einmal je Prozess aufgerufen werden.
#include <jni.h>
#include <android/log.h>
#include <pthread.h>
#include <unistd.h>
#include <cstdlib>
#include <cstring>
#include <string>
#include <vector>
#include "node.h"

static int logPipe[2];

// stdout/stderr von Node nach logcat (Tag "iptv-node")
static void *pumpLog(void *) {
    char buf[1024];
    ssize_t n;
    while ((n = read(logPipe[0], buf, sizeof(buf) - 1)) > 0) {
        buf[n] = 0;
        __android_log_write(ANDROID_LOG_INFO, "iptv-node", buf);
    }
    return nullptr;
}

extern "C" JNIEXPORT jint JNICALL
Java_org_iptvplayer_app_NodeService_startNode(JNIEnv *env, jclass, jobjectArray args, jstring dataDir, jstring tmpDir) {
    const char *data = env->GetStringUTFChars(dataDir, nullptr);
    const char *tmp = env->GetStringUTFChars(tmpDir, nullptr);
    setenv("IPTV_DATA", data, 1);
    setenv("TMPDIR", tmp, 1);
    env->ReleaseStringUTFChars(dataDir, data);
    env->ReleaseStringUTFChars(tmpDir, tmp);

    if (pipe(logPipe) == 0) {
        dup2(logPipe[1], 1);
        dup2(logPipe[1], 2);
        pthread_t t;
        if (pthread_create(&t, nullptr, pumpLog, nullptr) == 0) pthread_detach(t);
    }

    // libuv erwartet die Argumente in einem zusammenhaengenden Speicherblock
    jsize argc = env->GetArrayLength(args);
    std::string block;
    std::vector<size_t> offsets;
    for (jsize i = 0; i < argc; i++) {
        auto js = (jstring) env->GetObjectArrayElement(args, i);
        const char *s = env->GetStringUTFChars(js, nullptr);
        offsets.push_back(block.size());
        block.append(s);
        block.push_back('\0');
        env->ReleaseStringUTFChars(js, s);
    }
    char *mem = static_cast<char *>(malloc(block.size()));
    memcpy(mem, block.data(), block.size());
    std::vector<char *> argv;
    for (size_t off : offsets) argv.push_back(mem + off);
    argv.push_back(nullptr);

    return node::Start(argc, argv.data());
}
