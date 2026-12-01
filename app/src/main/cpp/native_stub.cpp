#include <jni.h>

extern "C" JNIEXPORT void JNICALL
Java_neo_sketchware_ai_local_NativeLlamaEngine_nativeInit(JNIEnv * env, jclass) {
    jclass exceptionClass = env->FindClass("java/lang/UnsupportedOperationException");
    if (exceptionClass != nullptr) {
        env->ThrowNew(exceptionClass, "On-device GGUF inference requires a 64-bit CPU ABI (arm64-v8a or x86_64).");
        env->DeleteLocalRef(exceptionClass);
    }
}
