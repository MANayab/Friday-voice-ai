#include <jni.h>
#include <android/log.h>
#include <llama.h>

#include <algorithm>
#include <atomic>
#include <chrono>
#include <cstdint>
#include <mutex>
#include <string>
#include <vector>

namespace {
constexpr const char * LOG_TAG = "FridayLlama";
std::mutex g_mutex;
llama_model * g_model = nullptr;
llama_context * g_context = nullptr;
const llama_vocab * g_vocab = nullptr;
bool g_backend_initialized = false;
std::atomic<bool> g_cancel_requested{false};

void release_engine() {
    if (g_context != nullptr) {
        llama_free(g_context);
        g_context = nullptr;
    }
    if (g_model != nullptr) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
    g_vocab = nullptr;
}

jstring to_java_string(JNIEnv * env, const std::string & value) {
    return env->NewStringUTF(value.c_str());
}

std::string format_token_ids(const std::vector<llama_token> & token_ids) {
    std::string result;
    for (size_t index = 0; index < token_ids.size(); ++index) {
        if (index > 0) result += ",";
        result += std::to_string(token_ids[index]);
    }
    return result;
}

jobjectArray generation_result(
    JNIEnv * env,
    const std::string & text,
    const std::string & ttft_ms,
    const std::string & generation_tps,
    const std::string & prompt_tokens,
    const std::string & output_tokens,
    const std::string & token_ids
) {
    jclass object_class = env->FindClass("java/lang/Object");
    if (object_class == nullptr) return nullptr;
    jobjectArray result = env->NewObjectArray(6, object_class, nullptr);
    if (result == nullptr) return nullptr;

    // Model output is UTF-8 bytes, never modified-UTF-8 JNI strings.
    jbyteArray output_bytes = env->NewByteArray(static_cast<jsize>(text.size()));
    if (output_bytes == nullptr) return nullptr;
    if (!text.empty()) {
        env->SetByteArrayRegion(
            output_bytes, 0, static_cast<jsize>(text.size()),
            reinterpret_cast<const jbyte *>(text.data())
        );
    }
    env->SetObjectArrayElement(result, 0, output_bytes);
    env->DeleteLocalRef(output_bytes);

    const std::string metrics[5] = {
        ttft_ms, generation_tps, prompt_tokens, output_tokens, token_ids
    };
    for (jsize i = 0; i < 5; ++i) {
        jstring value = to_java_string(env, metrics[i]);
        if (value == nullptr) return nullptr;
        env->SetObjectArrayElement(result, i + 1, value);
        env->DeleteLocalRef(value);
    }
    return result;
}

jobjectArray generation_error(JNIEnv * env, const std::string & message) {
    return generation_result(env, "ERROR: " + message, "0", "0", "0", "0", "");
}

bool add_batch_token(
    llama_batch_ext * batch,
    llama_token token,
    llama_pos position,
    bool output_logits
) {
    const int32_t index = llama_batch_ext_add_token(batch, 0, token);
    if (index < 0) return false;
    return llama_batch_ext_set_pos(batch, index, &position) &&
           llama_batch_ext_set_output_logits(batch, index, output_logits);
}

bool append_token_piece(const llama_vocab * vocab, llama_token token, std::string & output) {
    std::vector<char> piece(256);
    int32_t length = llama_token_to_piece(vocab, token, piece.data(),
                                          static_cast<int32_t>(piece.size()), 0, false);
    if (length < 0) {
        piece.resize(static_cast<size_t>(-length));
        length = llama_token_to_piece(vocab, token, piece.data(),
                                      static_cast<int32_t>(piece.size()), 0, false);
    }
    if (length < 0) return false;
    if (length > 0) output.append(piece.data(), static_cast<size_t>(length));
    return true;
}

bool tokenize_single_special(
    const llama_vocab * vocab,
    const std::string & text,
    llama_token & token
) {
    std::vector<llama_token> tokens(8);
    int32_t count = llama_tokenize(
        vocab, text.c_str(), static_cast<int32_t>(text.size()),
        tokens.data(), static_cast<int32_t>(tokens.size()), false, true
    );
    if (count < 0) {
        tokens.resize(static_cast<size_t>(-count));
        count = llama_tokenize(
            vocab, text.c_str(), static_cast<int32_t>(text.size()),
            tokens.data(), static_cast<int32_t>(tokens.size()), false, true
        );
    }
    if (count != 1) return false;
    token = tokens[0];
    return true;
}

bool is_stop_token(
    const llama_vocab * vocab,
    llama_token token,
    const std::vector<llama_token> & extra_stop_tokens
) {
    return llama_vocab_is_eog(vocab, token) ||
        std::find(extra_stop_tokens.begin(), extra_stop_tokens.end(), token) != extra_stop_tokens.end();
}
} // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_io_github_manayab_friday_FridayLlamaNative_nativeLoadModel(
    JNIEnv * env, jobject, jstring model_path, jint thread_count, jint context_size
) {
    const char * path = env->GetStringUTFChars(model_path, nullptr);
    if (path == nullptr) return to_java_string(env, "Could not read model path.");

    std::lock_guard<std::mutex> lock(g_mutex);
    release_engine();
    if (!g_backend_initialized) {
        llama_backend_init();
        g_backend_initialized = true;
    }

    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(path, model_params);
    env->ReleaseStringUTFChars(model_path, path);

    if (g_model == nullptr) {
        return to_java_string(env, "llama.cpp could not load this GGUF model.");
    }

    llama_context_params context_params = llama_context_default_params();
    context_params.n_ctx = static_cast<uint32_t>(std::max(256, context_size));
    context_params.n_batch = 1024;
    context_params.n_ubatch = 512;
    context_params.n_threads = std::max(1, static_cast<int>(thread_count));
    context_params.n_threads_batch = std::max(1, static_cast<int>(thread_count));
    context_params.no_perf = true;

    g_context = llama_init_from_model(g_model, context_params);
    if (g_context == nullptr) {
        release_engine();
        return to_java_string(env, "llama.cpp could not create an inference context.");
    }
    g_vocab = llama_model_get_vocab(g_model);
    if (g_vocab == nullptr) {
        release_engine();
        return to_java_string(env, "The selected GGUF file has no usable vocabulary.");
    }

    __android_log_print(ANDROID_LOG_INFO, LOG_TAG, "Model loaded: %s", llama_version());
    return nullptr;
}

extern "C" JNIEXPORT jobjectArray JNICALL
Java_io_github_manayab_friday_FridayLlamaNative_nativeGenerate(
    JNIEnv * env, jobject, jbyteArray prompt, jint max_new_tokens, jobjectArray stop_token_strings
) {
    if (prompt == nullptr) return generation_error(env, "Prompt bytes are missing.");
    const jsize prompt_length = env->GetArrayLength(prompt);
    std::string prompt_copy(static_cast<size_t>(prompt_length), '\0');
    if (prompt_length > 0) {
        env->GetByteArrayRegion(prompt, 0, prompt_length,
            reinterpret_cast<jbyte *>(prompt_copy.data()));
        if (env->ExceptionCheck()) return generation_error(env, "Could not read UTF-8 prompt bytes.");
    }

    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_model == nullptr || g_context == nullptr || g_vocab == nullptr) {
        return generation_error(env, "No model is loaded.");
    }

    if (g_cancel_requested.load()) return generation_error(env, "Generation cancelled.");

    std::vector<llama_token> extra_stop_tokens;
    if (stop_token_strings != nullptr) {
        const jsize stop_count = env->GetArrayLength(stop_token_strings);
        for (jsize index = 0; index < stop_count; ++index) {
            auto stop_string = static_cast<jstring>(
                env->GetObjectArrayElement(stop_token_strings, index)
            );
            if (stop_string == nullptr) continue;
            const char * chars = env->GetStringUTFChars(stop_string, nullptr);
            if (chars != nullptr) {
                llama_token stop_token = LLAMA_TOKEN_NULL;
                if (tokenize_single_special(g_vocab, chars, stop_token)) {
                    extra_stop_tokens.push_back(stop_token);
                } else {
                    __android_log_print(ANDROID_LOG_WARN, LOG_TAG,
                        "Configured stop marker did not map to one token: %s", chars);
                }
                env->ReleaseStringUTFChars(stop_string, chars);
            }
            env->DeleteLocalRef(stop_string);
        }
    }

    // Each request is independent; clear the model's KV/recurrent state first.
    llama_memory_clear(llama_get_memory(g_context), true);

    const auto request_start = std::chrono::steady_clock::now();
    std::vector<llama_token> tokens(4096);
    int32_t token_count = llama_tokenize(
        g_vocab, prompt_copy.c_str(), static_cast<int32_t>(prompt_copy.size()),
        tokens.data(), static_cast<int32_t>(tokens.size()), true, true
    );
    if (token_count < 0) {
        tokens.resize(static_cast<size_t>(-token_count));
        token_count = llama_tokenize(
            g_vocab, prompt_copy.c_str(), static_cast<int32_t>(prompt_copy.size()),
            tokens.data(), static_cast<int32_t>(tokens.size()), true, true
        );
    }
    if (token_count <= 0 || token_count > static_cast<int32_t>(llama_n_ctx(g_context))) {
        return generation_error(env, "Prompt is empty or exceeds the configured context.");
    }
    tokens.resize(static_cast<size_t>(token_count));

    llama_batch_ext * batch = llama_batch_ext_init(g_context);
    if (batch == nullptr) return generation_error(env, "Could not allocate the inference batch.");

    llama_batch_ext_clear(batch);
    for (int32_t i = 0; i < token_count; ++i) {
        const bool is_last = i == token_count - 1;
        if (!add_batch_token(batch, tokens[static_cast<size_t>(i)], i, is_last)) {
            llama_batch_ext_free(batch);
            return generation_error(env, "Could not add a prompt token to the inference batch.");
        }
    }

    if (g_cancel_requested.load()) {
        llama_batch_ext_free(batch);
        return generation_error(env, "Generation cancelled.");
    }

    const int32_t decode_status = llama_process(g_context, LLAMA_PROCESS_TYPE_DECODE, batch);
    if (decode_status != 0) {
        llama_batch_ext_free(batch);
        return generation_error(env, "Prompt evaluation failed (code " +
            std::to_string(decode_status) + ").");
    }

    llama_sampler * sampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
    if (sampler == nullptr) {
        llama_batch_ext_free(batch);
        return generation_error(env, "Could not create the sampler.");
    }
    llama_sampler_chain_add(sampler, llama_sampler_init_greedy());

    const int32_t output_limit = std::clamp(static_cast<int32_t>(max_new_tokens), 1, 128);
    std::string output;
    std::vector<llama_token> sampled_token_ids;
    int32_t generated = 0;
    llama_token current_token = llama_sampler_sample(sampler, g_context, -1);
    sampled_token_ids.push_back(current_token);
    const auto first_token_time = std::chrono::steady_clock::now();
    const double ttft_ms = std::chrono::duration<double, std::milli>(
        first_token_time - request_start
    ).count();

    if (!is_stop_token(g_vocab, current_token, extra_stop_tokens)) {
        if (!append_token_piece(g_vocab, current_token, output)) {
            llama_sampler_free(sampler);
            llama_batch_ext_free(batch);
            return generation_error(env, "Could not decode the first output token.");
        }
        generated = 1;
    }

    for (int32_t index = 1; index < output_limit; ++index) {
        if (g_cancel_requested.load()) {
            llama_sampler_free(sampler);
            llama_batch_ext_free(batch);
            return generation_error(env, "Generation cancelled.");
        }
        if (is_stop_token(g_vocab, current_token, extra_stop_tokens)) break;

        llama_batch_ext_clear(batch);
        const llama_pos position = token_count + index - 1;
        if (!add_batch_token(batch, current_token, position, true)) {
            llama_sampler_free(sampler);
            llama_batch_ext_free(batch);
            return generation_error(env, "Could not add a generated token to the inference batch.");
        }

        const int32_t status = llama_process(g_context, LLAMA_PROCESS_TYPE_DECODE, batch);
        if (status != 0) {
            llama_sampler_free(sampler);
            llama_batch_ext_free(batch);
            return generation_error(env, "Token generation failed (code " +
                std::to_string(status) + ").");
        }

        current_token = llama_sampler_sample(sampler, g_context, -1);
        sampled_token_ids.push_back(current_token);
        if (is_stop_token(g_vocab, current_token, extra_stop_tokens)) break;
        if (!append_token_piece(g_vocab, current_token, output)) {
            llama_sampler_free(sampler);
            llama_batch_ext_free(batch);
            return generation_error(env, "Could not decode an output token.");
        }
        ++generated;
    }

    const auto generation_end = std::chrono::steady_clock::now();
    const double generation_seconds = std::chrono::duration<double>(
        generation_end - first_token_time
    ).count();
    const double generation_tps = generated > 1 && generation_seconds > 0.0
        ? static_cast<double>(generated - 1) / generation_seconds
        : 0.0;

    llama_sampler_free(sampler);
    llama_batch_ext_free(batch);
    return generation_result(
        env, output, std::to_string(ttft_ms), std::to_string(generation_tps),
        std::to_string(token_count), std::to_string(generated),
        format_token_ids(sampled_token_ids)
    );
}

extern "C" JNIEXPORT void JNICALL
Java_io_github_manayab_friday_FridayLlamaNative_nativeUnloadModel(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(g_mutex);
    release_engine();
}

extern "C" JNIEXPORT void JNICALL
Java_io_github_manayab_friday_FridayLlamaNative_nativeSetCancellation(
    JNIEnv *, jobject, jboolean cancelled
) {
    g_cancel_requested.store(cancelled == JNI_TRUE);
}
