#include <jni.h>
#include <android/log.h>
#include <llama.h>
#include <algorithm>
#include <cstdint>
#include <memory>
#include <mutex>
#include <stdexcept>
#include <string>
#include <vector>

#define TAG "JARVIS_LLAMA"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

struct JarvisModel {
    llama_model * model = nullptr;
    llama_context * context = nullptr;
    std::mutex mutex;
    ~JarvisModel() {
        if (context) llama_free(context);
        if (model) llama_model_free(model);
    }
};

static void throwJava(JNIEnv * env, const char * message) {
    jclass cls = env->FindClass("java/lang/IllegalStateException");
    if (cls) env->ThrowNew(cls, message ? message : "Falha nativa no llama.cpp.");
}

// Java strings are UTF-16. Convert explicitly instead of relying on JNI modified UTF-8.
static std::string toUtf8(JNIEnv * env, jstring value) {
    if (!value) return {};
    const jsize length = env->GetStringLength(value);
    const jchar * chars = env->GetStringChars(value, nullptr);
    if (!chars) throw std::runtime_error("Não foi possível ler texto Java.");
    std::string out;
    out.reserve(static_cast<size_t>(length) * 3);
    for (jsize i = 0; i < length; ++i) {
        uint32_t cp = chars[i];
        if (cp >= 0xD800 && cp <= 0xDBFF && i + 1 < length) {
            const uint32_t low = chars[i + 1];
            if (low >= 0xDC00 && low <= 0xDFFF) {
                cp = 0x10000 + ((cp - 0xD800) << 10) + (low - 0xDC00);
                ++i;
            }
        }
        if (cp <= 0x7F) out.push_back(static_cast<char>(cp));
        else if (cp <= 0x7FF) {
            out.push_back(static_cast<char>(0xC0 | (cp >> 6)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        } else if (cp <= 0xFFFF) {
            out.push_back(static_cast<char>(0xE0 | (cp >> 12)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        } else {
            out.push_back(static_cast<char>(0xF0 | (cp >> 18)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 12) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        }
    }
    env->ReleaseStringChars(value, chars);
    return out;
}

// Decode valid UTF-8 from llama.cpp into Java UTF-16, replacing malformed sequences.
static jstring fromUtf8(JNIEnv * env, const std::string & input) {
    std::vector<jchar> out;
    out.reserve(input.size());
    size_t i = 0;
    while (i < input.size()) {
        const uint8_t c = static_cast<uint8_t>(input[i]);
        uint32_t cp = 0xFFFD;
        size_t n = 1;
        if (c <= 0x7F) cp = c;
        else if ((c & 0xE0) == 0xC0 && i + 1 < input.size()) {
            cp = ((c & 0x1F) << 6) | (static_cast<uint8_t>(input[i+1]) & 0x3F); n = 2;
        } else if ((c & 0xF0) == 0xE0 && i + 2 < input.size()) {
            cp = ((c & 0x0F) << 12) | ((static_cast<uint8_t>(input[i+1]) & 0x3F) << 6) | (static_cast<uint8_t>(input[i+2]) & 0x3F); n = 3;
        } else if ((c & 0xF8) == 0xF0 && i + 3 < input.size()) {
            cp = ((c & 0x07) << 18) | ((static_cast<uint8_t>(input[i+1]) & 0x3F) << 12) | ((static_cast<uint8_t>(input[i+2]) & 0x3F) << 6) | (static_cast<uint8_t>(input[i+3]) & 0x3F); n = 4;
        }
        i += n;
        if (cp <= 0xFFFF) out.push_back(static_cast<jchar>(cp));
        else if (cp <= 0x10FFFF) {
            cp -= 0x10000;
            out.push_back(static_cast<jchar>(0xD800 + (cp >> 10)));
            out.push_back(static_cast<jchar>(0xDC00 + (cp & 0x3FF)));
        } else out.push_back(static_cast<jchar>(0xFFFD));
    }
    return env->NewString(out.data(), static_cast<jsize>(out.size()));
}

struct BatchGuard {
    llama_batch value;
    explicit BatchGuard(int32_t count) : value(llama_batch_init(count, 0, 1)) {
        if (!value.token || !value.pos || !value.n_seq_id || !value.seq_id || !value.logits) {
            llama_batch_free(value);
            throw std::runtime_error("Não foi possível alocar batch llama.cpp.");
        }
    }
    ~BatchGuard() { llama_batch_free(value); }
    BatchGuard(const BatchGuard &) = delete;
    BatchGuard & operator=(const BatchGuard &) = delete;
};

extern "C" JNIEXPORT jlong JNICALL
Java_com_stark_jarvis_core_ai_LlamaCppNative_nativeLoadModel(
        JNIEnv * env, jobject, jstring modelPath, jint contextSize, jint threads) {
    try {
        static std::once_flag backendFlag;
        std::call_once(backendFlag, [] { llama_backend_init(); });
        auto holder = std::make_unique<JarvisModel>();
        const std::string path = toUtf8(env, modelPath);
        llama_model_params modelParams = llama_model_default_params();
        modelParams.n_gpu_layers = 0;
        holder->model = llama_model_load_from_file(path.c_str(), modelParams);
        if (!holder->model) throw std::runtime_error("llama.cpp não conseguiu abrir o modelo GGUF.");

        llama_context_params contextParams = llama_context_default_params();
        contextParams.n_ctx = static_cast<uint32_t>(std::max(512, contextSize));
        contextParams.n_batch = 512;
        contextParams.n_ubatch = 256;
        contextParams.n_threads = std::max(2, threads);
        contextParams.n_threads_batch = std::max(2, threads);
        holder->context = llama_init_from_model(holder->model, contextParams);
        if (!holder->context) throw std::runtime_error("llama.cpp não conseguiu criar o contexto de inferência.");
        return reinterpret_cast<jlong>(holder.release());
    } catch (const std::exception & e) {
        LOGE("Load error: %s", e.what());
        throwJava(env, e.what());
        return 0;
    } catch (...) {
        throwJava(env, "Erro nativo desconhecido ao carregar o Gemma.");
        return 0;
    }
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_stark_jarvis_core_ai_LlamaCppNative_nativeGenerate(
        JNIEnv * env, jobject, jlong handle, jstring promptValue, jint maxTokens, jfloat temperature) {
    auto * model = reinterpret_cast<JarvisModel *>(handle);
    if (!model || !model->context || !model->model) {
        throwJava(env, "Motor llama.cpp não inicializado.");
        return nullptr;
    }
    std::lock_guard<std::mutex> guard(model->mutex);
    try {
        const std::string userText = toUtf8(env, promptValue);
        const llama_chat_message messages[] = {{"user", userText.c_str()}};
        const char * tmpl = llama_model_chat_template(model->model, nullptr);
        if (!tmpl || !*tmpl) throw std::runtime_error("O GGUF não fornece um template de conversa compatível.");

        std::vector<char> formatted(std::max<size_t>(8192, userText.size() * 4 + 2048));
        int32_t promptLength = llama_chat_apply_template(
                tmpl, messages, 1, true, formatted.data(), static_cast<int32_t>(formatted.size()));
        // In llama.cpp b12760, a positive return value is the required byte count
        // even when the supplied buffer is too small. A negative value means the
        // template itself could not be applied.
        if (promptLength < 0) {
            throw std::runtime_error("O template de conversa do modelo não é compatível com llama.cpp.");
        }
        if (static_cast<size_t>(promptLength) >= formatted.size()) {
            formatted.resize(static_cast<size_t>(promptLength) + 1);
            promptLength = llama_chat_apply_template(
                    tmpl, messages, 1, true, formatted.data(), static_cast<int32_t>(formatted.size()));
        }
        if (promptLength <= 0 || static_cast<size_t>(promptLength) >= formatted.size()) {
            throw std::runtime_error("Não foi possível formatar o prompt do Gemma após redimensionar o buffer.");
        }

        const llama_vocab * vocab = llama_model_get_vocab(model->model);
        if (!vocab) throw std::runtime_error("Vocabulário do modelo indisponível.");
        int32_t tokenCount = -llama_tokenize(vocab, formatted.data(), promptLength, nullptr, 0, true, true);
        if (tokenCount <= 0 || tokenCount > static_cast<int32_t>(llama_n_ctx(model->context)) - 8)
            throw std::runtime_error("Prompt excede o contexto disponível. Reduza o contexto de tela ou as memórias.");
        std::vector<llama_token> tokens(static_cast<size_t>(tokenCount));
        tokenCount = llama_tokenize(vocab, formatted.data(), promptLength, tokens.data(), tokenCount, true, true);
        if (tokenCount <= 0) throw std::runtime_error("Falha ao tokenizar o prompt.");

        llama_memory_clear(llama_get_memory(model->context), true);
        int32_t consumed = 0;
        while (consumed < tokenCount) {
            const int32_t count = std::min(512, tokenCount - consumed);
            BatchGuard batch(count);
            batch.value.n_tokens = count;
            for (int32_t i = 0; i < count; ++i) {
                const int32_t absolute = consumed + i;
                batch.value.token[i] = tokens[absolute];
                batch.value.pos[i] = absolute;
                batch.value.n_seq_id[i] = 1;
                batch.value.seq_id[i][0] = 0;
                batch.value.logits[i] = (absolute == tokenCount - 1);
            }
            const int decodeResult = llama_decode(model->context, batch.value);
            if (decodeResult != 0) throw std::runtime_error("llama.cpp falhou ao processar o prompt (código " + std::to_string(decodeResult) + ").");
            consumed += count;
        }

        llama_sampler * rawSampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
        if (!rawSampler) throw std::runtime_error("Não foi possível criar o sampler.");
        std::unique_ptr<llama_sampler, decltype(&llama_sampler_free)> sampler(rawSampler, llama_sampler_free);
        auto addSampler = [&](llama_sampler * item) {
            if (!item) throw std::runtime_error("Falha ao criar componente do sampler.");
            llama_sampler_chain_add(sampler.get(), item);
        };
        addSampler(llama_sampler_init_top_k(40));
        addSampler(llama_sampler_init_top_p(0.9f, 1));
        addSampler(llama_sampler_init_temp(std::max(0.05f, temperature)));
        addSampler(llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

        std::string output;
        const int32_t limit = std::max(1, std::min(1024, static_cast<int32_t>(maxTokens)));
        int32_t position = tokenCount;
        for (int32_t i = 0; i < limit && position < static_cast<int32_t>(llama_n_ctx(model->context)); ++i) {
            const llama_token token = llama_sampler_sample(sampler.get(), model->context, -1);
            llama_sampler_accept(sampler.get(), token);
            if (llama_vocab_is_eog(vocab, token)) break;
            std::vector<char> piece(512);
            int32_t pieceLength = llama_token_to_piece(vocab, token, piece.data(), static_cast<int32_t>(piece.size()), 0, true);
            if (pieceLength < 0) {
                piece.resize(static_cast<size_t>(-pieceLength));
                pieceLength = llama_token_to_piece(vocab, token, piece.data(), static_cast<int32_t>(piece.size()), 0, true);
            }
            if (pieceLength > 0) output.append(piece.data(), static_cast<size_t>(pieceLength));
            BatchGuard next(1);
            next.value.n_tokens = 1;
            next.value.token[0] = token;
            next.value.pos[0] = position++;
            next.value.n_seq_id[0] = 1;
            next.value.seq_id[0][0] = 0;
            next.value.logits[0] = 1;
            const int nextResult = llama_decode(model->context, next.value);
            if (nextResult != 0) throw std::runtime_error("llama.cpp falhou durante a geração (código " + std::to_string(nextResult) + ").");
        }
        if (output.empty()) throw std::runtime_error("Gemma terminou a geração sem produzir texto.");
        return fromUtf8(env, output);
    } catch (const std::exception & e) {
        LOGE("Inference error: %s", e.what());
        throwJava(env, e.what());
        return nullptr;
    } catch (...) {
        throwJava(env, "Erro nativo desconhecido durante a inferência.");
        return nullptr;
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_stark_jarvis_core_ai_LlamaCppNative_nativeFree(JNIEnv *, jobject, jlong handle) {
    auto * model = reinterpret_cast<JarvisModel *>(handle);
    delete model;
}
