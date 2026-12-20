// Reads the games in RomM for RomMFilesProvider, with the engine of the RomM kit.

#include <algorithm>
#include <memory>
#include <string>

#include <jni.h>

#include "RomMEngine.h"

namespace
{

RomM::OpenFile* fromHandle(jlong handle)
{
    return reinterpret_cast<RomM::OpenFile*>(handle);
}

}

extern "C"
{

JNIEXPORT jlong JNICALL
Java_me_magnum_melonds_romm_RomMFileReader_open(JNIEnv* env, jobject thiz, jstring path)
{
    const char* chars = env->GetStringUTFChars(path, nullptr);
    if (chars == nullptr)
        return 0;
    std::unique_ptr<RomM::OpenFile> file = RomM::OpenFile::Open(chars);
    env->ReleaseStringUTFChars(path, chars);
    return reinterpret_cast<jlong>(file.release());
}

JNIEXPORT jlong JNICALL
Java_me_magnum_melonds_romm_RomMFileReader_size(JNIEnv* env, jobject thiz, jlong handle)
{
    return static_cast<jlong>(fromHandle(handle)->Size());
}

JNIEXPORT jint JNICALL
Java_me_magnum_melonds_romm_RomMFileReader_read(JNIEnv* env, jobject thiz, jlong handle, jlong offset, jint size, jbyteArray data)
{
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (bytes == nullptr)
        return 0;
    const jint wanted = std::min(size, env->GetArrayLength(data));
    const std::size_t read = fromHandle(handle)->Read(static_cast<std::uint64_t>(offset), reinterpret_cast<std::uint8_t*>(bytes), static_cast<std::size_t>(wanted));
    env->ReleaseByteArrayElements(data, bytes, 0);
    return static_cast<jint>(read);
}

JNIEXPORT void JNICALL
Java_me_magnum_melonds_romm_RomMFileReader_close(JNIEnv* env, jobject thiz, jlong handle)
{
    delete fromHandle(handle);
}

JNIEXPORT void JNICALL
Java_me_magnum_melonds_romm_RomMFileReader_quitGame(JNIEnv* env, jobject thiz)
{
    RomM::QuitGame();
}

}
