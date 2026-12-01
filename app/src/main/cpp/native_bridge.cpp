#include <jni.h>
#include <llama.h>
#include <algorithm>
#include <atomic>
#include <chrono>
#include <climits>
#include <cstdint>
#include <cstring>
#include <memory>
#include <mutex>
#include <new>
#include <stdexcept>
#include <string>
#include <vector>

namespace {

struct NativeSession {
    llama_model * model = nullptr;
    llama_context * context = nullptr;
    std::atomic<bool> cancelled{false};
    int contextSize = 2048;

    ~NativeSession() {
        if (context != nullptr) {
            llama_free(context);
            context = nullptr;
        }
        if (model != nullptr) {
            llama_model_free(model);
            model = nullptr;
        }
    }
};

std::once_flag backendInitFlag;

void throwJava(JNIEnv * env, const char * className, const std::string & message) {
    jclass exceptionClass = env->FindClass(className);
    if (exceptionClass != nullptr) {
        env->ThrowNew(exceptionClass, message.c_str());
        env->DeleteLocalRef(exceptionClass);
    }
}

std::string fromJavaString(JNIEnv * env, jstring value) {
    if (value == nullptr) return {};
    const jchar * chars = env->GetStringChars(value, nullptr);
    if (chars == nullptr) return {};
    jsize length = env->GetStringLength(value);
    std::string result;
    result.reserve(static_cast<size_t>(length) * 3);
    for (jsize i = 0; i < length; ++i) {
        uint32_t codePoint = chars[i];
        if (codePoint >= 0xd800 && codePoint <= 0xdbff && i + 1 < length) {
            uint32_t low = chars[i + 1];
            if (low >= 0xdc00 && low <= 0xdfff) {
                codePoint = 0x10000 + ((codePoint - 0xd800) << 10) + (low - 0xdc00);
                ++i;
            } else {
                codePoint = 0xfffd;
            }
        } else if (codePoint >= 0xdc00 && codePoint <= 0xdfff) {
            codePoint = 0xfffd;
        }
        if (codePoint <= 0x7f) {
            result.push_back(static_cast<char>(codePoint));
        } else if (codePoint <= 0x7ff) {
            result.push_back(static_cast<char>(0xc0 | (codePoint >> 6)));
            result.push_back(static_cast<char>(0x80 | (codePoint & 0x3f)));
        } else if (codePoint <= 0xffff) {
            result.push_back(static_cast<char>(0xe0 | (codePoint >> 12)));
            result.push_back(static_cast<char>(0x80 | ((codePoint >> 6) & 0x3f)));
            result.push_back(static_cast<char>(0x80 | (codePoint & 0x3f)));
        } else {
            result.push_back(static_cast<char>(0xf0 | (codePoint >> 18)));
            result.push_back(static_cast<char>(0x80 | ((codePoint >> 12) & 0x3f)));
            result.push_back(static_cast<char>(0x80 | ((codePoint >> 6) & 0x3f)));
            result.push_back(static_cast<char>(0x80 | (codePoint & 0x3f)));
        }
    }
    env->ReleaseStringChars(value, chars);
    return result;
}

jstring toJavaString(JNIEnv * env, const std::string & value) {
    std::vector<jchar> output;
    output.reserve(value.size());
    const unsigned char * bytes = reinterpret_cast<const unsigned char *>(value.data());
    size_t i = 0;
    while (i < value.size()) {
        uint32_t codePoint = 0xfffd;
        unsigned char first = bytes[i];
        size_t count = 1;
        if (first < 0x80) {
            codePoint = first;
        } else if ((first & 0xe0) == 0xc0 && i + 1 < value.size() && (bytes[i + 1] & 0xc0) == 0x80) {
            codePoint = ((first & 0x1f) << 6) | (bytes[i + 1] & 0x3f);
            count = 2;
            if (codePoint < 0x80) codePoint = 0xfffd;
        } else if ((first & 0xf0) == 0xe0 && i + 2 < value.size() &&
                   (bytes[i + 1] & 0xc0) == 0x80 && (bytes[i + 2] & 0xc0) == 0x80) {
            codePoint = ((first & 0x0f) << 12) | ((bytes[i + 1] & 0x3f) << 6) | (bytes[i + 2] & 0x3f);
            count = 3;
            if (codePoint < 0x800 || (codePoint >= 0xd800 && codePoint <= 0xdfff)) codePoint = 0xfffd;
        } else if ((first & 0xf8) == 0xf0 && i + 3 < value.size() &&
                   (bytes[i + 1] & 0xc0) == 0x80 && (bytes[i + 2] & 0xc0) == 0x80 && (bytes[i + 3] & 0xc0) == 0x80) {
            codePoint = ((first & 0x07) << 18) | ((bytes[i + 1] & 0x3f) << 12) |
                        ((bytes[i + 2] & 0x3f) << 6) | (bytes[i + 3] & 0x3f);
            count = 4;
            if (codePoint < 0x10000 || codePoint > 0x10ffff) codePoint = 0xfffd;
        }
        if (codePoint <= 0xffff) {
            output.push_back(static_cast<jchar>(codePoint));
        } else {
            codePoint -= 0x10000;
            output.push_back(static_cast<jchar>(0xd800 + (codePoint >> 10)));
            output.push_back(static_cast<jchar>(0xdc00 + (codePoint & 0x3ff)));
        }
        i += count;
    }
    if (output.empty()) return env->NewStringUTF("");
    return env->NewString(output.data(), static_cast<jsize>(output.size()));
}

bool abortDecode(void * userData) {
    auto * session = static_cast<NativeSession *>(userData);
    return session == nullptr || session->cancelled.load(std::memory_order_relaxed);
}

std::string applyChatTemplate(llama_model * model, const std::string & systemPrompt,
                              const std::string & userPrompt, bool & usedTemplate) {
    usedTemplate = false;
    const char * chatTemplate = llama_model_chat_template(model, nullptr);
    if (chatTemplate != nullptr && chatTemplate[0] != '\0') {
        std::vector<llama_chat_message> messages;
        if (!systemPrompt.empty()) messages.push_back({"system", systemPrompt.c_str()});
        messages.push_back({"user", userPrompt.c_str()});
        int32_t required = llama_chat_apply_template(chatTemplate, messages.data(), messages.size(), true, nullptr, 0);
        if (required > 0 && required < INT_MAX) {
            std::vector<char> buffer(static_cast<size_t>(required) + 1, '\0');
            int32_t written = llama_chat_apply_template(chatTemplate, messages.data(), messages.size(), true,
                                                        buffer.data(), static_cast<int32_t>(buffer.size()));
            if (written > 0 && written <= required) {
                usedTemplate = true;
                return std::string(buffer.data(), static_cast<size_t>(written));
            }
        }
    }
    std::string prompt;
    if (!systemPrompt.empty()) prompt = "System: " + systemPrompt + "\n\n";
    prompt += "User: " + userPrompt + "\n\nAssistant:";
    return prompt;
}

std::vector<llama_token> tokenize(const llama_vocab * vocab, const std::string & prompt, bool hasSpecialTokens) {
    if (prompt.size() > static_cast<size_t>(INT_MAX)) throw std::runtime_error("Prompt is too large to tokenize.");
    bool addSpecial = !hasSpecialTokens;
    bool parseSpecial = hasSpecialTokens;
    int32_t needed = llama_tokenize(vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()), nullptr, 0, addSpecial, parseSpecial);
    if (needed == INT32_MIN) throw std::runtime_error("Prompt tokenization exceeded the supported limit.");
    if (needed < 0) needed = -needed;
    if (needed <= 0) throw std::runtime_error("The model produced no prompt tokens.");
    std::vector<llama_token> tokens(static_cast<size_t>(needed));
    int32_t actual = llama_tokenize(vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()), tokens.data(), needed, addSpecial, parseSpecial);
    if (actual < 0) {
        tokens.resize(static_cast<size_t>(-actual));
        actual = llama_tokenize(vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()), tokens.data(),
                               static_cast<int32_t>(tokens.size()), true, false);
    }
    if (actual <= 0) throw std::runtime_error("Could not tokenize this prompt. Try shorter text.");
    tokens.resize(static_cast<size_t>(actual));
    return tokens;
}

size_t completeUtf8Prefix(const std::string & text) {
    if (text.empty()) return 0;
    size_t i = text.size();
    size_t continuation = 0;
    while (i > 0 && (static_cast<unsigned char>(text[i - 1]) & 0xc0) == 0x80 && continuation < 3) {
        --i;
        ++continuation;
    }
    if (i == 0) return 0;
    unsigned char lead = static_cast<unsigned char>(text[i - 1]);
    size_t expected = lead < 0x80 ? 1 : ((lead & 0xe0) == 0xc0 ? 2 : ((lead & 0xf0) == 0xe0 ? 3 : ((lead & 0xf8) == 0xf0 ? 4 : 1)));
    size_t actual = continuation + 1;
    return actual < expected ? i - 1 : text.size();
}

void notifyToken(JNIEnv * env, jobject callback, jmethodID onToken, const std::string & token) {
    if (token.empty()) return;
    jstring javaToken = toJavaString(env, token);
    if (javaToken == nullptr) return;
    env->CallVoidMethod(callback, onToken, javaToken);
    env->DeleteLocalRef(javaToken);
    if (env->ExceptionCheck()) env->ExceptionClear();
}

}

extern "C" JNIEXPORT void JNICALL
Java_neo_sketchware_ai_local_NativeLlamaEngine_nativeInit(JNIEnv * env, jclass) {
    try {
        std::call_once(backendInitFlag, [] { llama_backend_init(); });
    } catch (...) {
        throwJava(env, "java/lang/IllegalStateException", "Could not initialize the llama.cpp CPU backend.");
    }
}

extern "C" JNIEXPORT jlong JNICALL
Java_neo_sketchware_ai_local_NativeLlamaEngine_nativeLoadModel(JNIEnv * env, jclass, jstring modelPath,
                                                               jint contextSize, jint threads) {
    std::string path = fromJavaString(env, modelPath);
    if (path.empty()) {
        throwJava(env, "java/lang/IllegalArgumentException", "Choose a GGUF model file.");
        return 0;
    }
    std::unique_ptr<NativeSession> session(new (std::nothrow) NativeSession());
    if (!session) {
        throwJava(env, "java/lang/OutOfMemoryError", "Not enough memory to create a native model session.");
        return 0;
    }
    try {
        llama_model_params modelParams = llama_model_default_params();
        modelParams.n_gpu_layers = 0;
        session->model = llama_model_load_from_file(path.c_str(), modelParams);
        if (session->model == nullptr) {
            throw std::runtime_error("llama.cpp could not load this GGUF file. It may be incomplete, unsupported, or too large for available memory.");
        }
        uint32_t trainedContext = static_cast<uint32_t>(std::max(128, llama_model_n_ctx_train(session->model)));
        uint32_t requestedContext = static_cast<uint32_t>(std::max(512, std::min(8192, static_cast<int>(contextSize))));
        session->contextSize = static_cast<int>(std::min(requestedContext, trainedContext));
        llama_context_params contextParams = llama_context_default_params();
        contextParams.n_ctx = static_cast<uint32_t>(session->contextSize);
        contextParams.n_batch = std::min<uint32_t>(static_cast<uint32_t>(session->contextSize), 256);
        contextParams.n_ubatch = std::min<uint32_t>(contextParams.n_batch, 128);
        int safeThreads = std::max(1, std::min(8, static_cast<int>(threads)));
        contextParams.n_threads = safeThreads;
        contextParams.n_threads_batch = safeThreads;
        contextParams.abort_callback = abortDecode;
        contextParams.abort_callback_data = session.get();
        session->context = llama_init_from_model(session->model, contextParams);
        if (session->context == nullptr) {
            throw std::runtime_error("Could not allocate the model context. Try a smaller GGUF model or lower context size.");
        }
        return reinterpret_cast<jlong>(session.release());
    } catch (const std::bad_alloc &) {
        throwJava(env, "java/lang/OutOfMemoryError", "The selected GGUF model needs more memory than this device can provide.");
    } catch (const std::exception & error) {
        throwJava(env, "java/lang/IllegalStateException", error.what());
    } catch (...) {
        throwJava(env, "java/lang/IllegalStateException", "Unknown error while loading the GGUF model.");
    }
    return 0;
}

extern "C" JNIEXPORT jstring JNICALL
Java_neo_sketchware_ai_local_NativeLlamaEngine_nativeGenerate(JNIEnv * env, jclass, jlong handle,
                                                              jstring systemPromptValue, jstring userPromptValue,
                                                              jint maxTokens, jfloat temperature, jfloat topP,
                                                              jobject callback) {
    auto * session = reinterpret_cast<NativeSession *>(handle);
    if (session == nullptr || session->model == nullptr || session->context == nullptr || callback == nullptr) {
        throwJava(env, "java/lang/IllegalStateException", "The on-device model is not loaded.");
        return nullptr;
    }
    session->cancelled.store(false, std::memory_order_relaxed);
    try {
        jclass callbackClass = env->GetObjectClass(callback);
        if (callbackClass == nullptr) throw std::runtime_error("Could not access the generation callback.");
        jmethodID onToken = env->GetMethodID(callbackClass, "onToken", "(Ljava/lang/String;)V");
        jmethodID isCancelled = env->GetMethodID(callbackClass, "isCancelled", "()Z");
        env->DeleteLocalRef(callbackClass);
        if (onToken == nullptr || isCancelled == nullptr) throw std::runtime_error("The generation callback is incomplete.");

        std::string systemPrompt = fromJavaString(env, systemPromptValue);
        std::string userPrompt = fromJavaString(env, userPromptValue);
        if (userPrompt.empty()) throw std::runtime_error("Enter a message to send.");
        bool usedChatTemplate = false;
        std::string formattedPrompt = applyChatTemplate(session->model, systemPrompt, userPrompt, usedChatTemplate);
        const llama_vocab * vocab = llama_model_get_vocab(session->model);
        if (vocab == nullptr) throw std::runtime_error("The selected model has no usable vocabulary.");
        std::vector<llama_token> tokens = tokenize(vocab, formattedPrompt, usedChatTemplate);
        const int contextLimit = static_cast<int>(llama_n_ctx(session->context));
        if (tokens.size() >= static_cast<size_t>(contextLimit - 8)) {
            throw std::runtime_error("This message and conversation history exceed the model context. Clear chat history or shorten the prompt.");
        }
        int outputLimit = std::max(1, std::min(static_cast<int>(maxTokens), contextLimit - static_cast<int>(tokens.size()) - 4));
        llama_memory_clear(llama_get_memory(session->context), false);

        int batchLimit = static_cast<int>(llama_n_batch(session->context));
        if (batchLimit < 1) batchLimit = 128;
        for (size_t offset = 0; offset < tokens.size(); offset += static_cast<size_t>(batchLimit)) {
            if (session->cancelled.load(std::memory_order_relaxed) || env->CallBooleanMethod(callback, isCancelled) == JNI_TRUE) {
                session->cancelled.store(true, std::memory_order_relaxed);
                break;
            }
            size_t count = std::min(static_cast<size_t>(batchLimit), tokens.size() - offset);
            llama_batch batch = llama_batch_get_one(tokens.data() + offset, static_cast<int32_t>(count));
            int decodeResult = llama_decode(session->context, batch);
            if (decodeResult != 0) {
                if (session->cancelled.load(std::memory_order_relaxed)) break;
                throw std::runtime_error("The model could not process the prompt. Reduce the input length or choose a smaller model.");
            }
        }

        std::string complete;
        if (!session->cancelled.load(std::memory_order_relaxed)) {
            std::unique_ptr<llama_sampler, decltype(&llama_sampler_free)> sampler(
                    llama_sampler_chain_init(llama_sampler_chain_default_params()), &llama_sampler_free);
            if (!sampler) throw std::runtime_error("Could not initialize the text sampler.");
            auto addSampler = [&sampler](llama_sampler * item) {
                if (item == nullptr) throw std::runtime_error("Could not initialize a sampling component.");
                llama_sampler_chain_add(sampler.get(), item);
            };
            float safeTemperature = std::max(0.05f, std::min(2.0f, static_cast<float>(temperature)));
            float safeTopP = std::max(0.05f, std::min(1.0f, static_cast<float>(topP)));
            addSampler(llama_sampler_init_top_k(40));
            addSampler(llama_sampler_init_top_p(safeTopP, 1));
            addSampler(llama_sampler_init_temp(safeTemperature));
            uint32_t seed = static_cast<uint32_t>(std::chrono::steady_clock::now().time_since_epoch().count());
            addSampler(llama_sampler_init_dist(seed));

            std::string pending;
            for (int generated = 0; generated < outputLimit; ++generated) {
                if (session->cancelled.load(std::memory_order_relaxed) || env->CallBooleanMethod(callback, isCancelled) == JNI_TRUE) {
                    session->cancelled.store(true, std::memory_order_relaxed);
                    break;
                }
                llama_token token = llama_sampler_sample(sampler.get(), session->context, -1);
                llama_sampler_accept(sampler.get(), token);
                if (llama_vocab_is_eog(vocab, token)) break;
                int32_t capacity = 256;
                std::vector<char> piece(static_cast<size_t>(capacity));
                int32_t pieceLength = llama_token_to_piece(vocab, token, piece.data(), capacity, 0, false);
                if (pieceLength < 0) {
                    int32_t required = -pieceLength;
                    if (required <= 0 || required > (1 << 20)) throw std::runtime_error("Model token output exceeded the safe buffer limit.");
                    piece.resize(static_cast<size_t>(required));
                    pieceLength = llama_token_to_piece(vocab, token, piece.data(), static_cast<int32_t>(piece.size()), 0, false);
                }
                if (pieceLength > static_cast<int32_t>(piece.size())) throw std::runtime_error("Model returned an invalid token buffer size.");
                if (pieceLength > 0) {
                    std::string tokenText(piece.data(), static_cast<size_t>(pieceLength));
                    complete += tokenText;
                    pending += tokenText;
                    size_t safeLength = completeUtf8Prefix(pending);
                    if (safeLength > 0) {
                        notifyToken(env, callback, onToken, pending.substr(0, safeLength));
                        pending.erase(0, safeLength);
                    }
                }
                llama_batch nextBatch = llama_batch_get_one(&token, 1);
                int decodeResult = llama_decode(session->context, nextBatch);
                if (decodeResult != 0) {
                    if (session->cancelled.load(std::memory_order_relaxed)) break;
                    throw std::runtime_error("Text generation stopped because the model context could not decode the next token.");
                }
            }
            if (!pending.empty()) notifyToken(env, callback, onToken, pending);
        }
        return toJavaString(env, complete);
    } catch (const std::bad_alloc &) {
        throwJava(env, "java/lang/OutOfMemoryError", "The model ran out of memory while generating text. Try a smaller model or shorter context.");
    } catch (const std::exception & error) {
        throwJava(env, "java/lang/IllegalStateException", error.what());
    } catch (...) {
        throwJava(env, "java/lang/IllegalStateException", "Unknown error during on-device generation.");
    }
    return nullptr;
}

extern "C" JNIEXPORT void JNICALL
Java_neo_sketchware_ai_local_NativeLlamaEngine_nativeCancel(JNIEnv *, jclass, jlong handle) {
    auto * session = reinterpret_cast<NativeSession *>(handle);
    if (session != nullptr) session->cancelled.store(true, std::memory_order_relaxed);
}

extern "C" JNIEXPORT void JNICALL
Java_neo_sketchware_ai_local_NativeLlamaEngine_nativeUnload(JNIEnv *, jclass, jlong handle) {
    auto * session = reinterpret_cast<NativeSession *>(handle);
    if (session == nullptr) return;
    session->cancelled.store(true, std::memory_order_relaxed);
    delete session;
}
