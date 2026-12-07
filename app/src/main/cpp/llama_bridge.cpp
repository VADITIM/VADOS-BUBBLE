#include <jni.h>
#include <android/log.h>
#include <unistd.h>
#include <algorithm>
#include <string>
#include <vector>

#include "chat.h"
#include "common.h"
#include "sampling.h"
#include "llama.h"

constexpr int CONTEXT_SIZE = 4096;
constexpr int BATCH_SIZE = 512;
constexpr int ANSWER_LIMIT = 1024;

static llama_model * model;
static llama_context * context;
static common_chat_templates_ptr templates;
static common_sampler * sampler;
static common_params_sampling sampling;
static std::vector<common_chat_msg> messages;
static llama_tokens decoded;
static std::string pending;
static std::string answer;
static int generated;

static void logToAndroid(ggml_log_level level, const char * text, void *) {
    if (level >= GGML_LOG_LEVEL_WARN) __android_log_write(ANDROID_LOG_WARN, "IslandBubble", text);
}

static bool decode(const llama_tokens & tokens, size_t from, bool wantsLogits) {
    common_batch batch(context);
    for (size_t start = from; start < tokens.size(); start += BATCH_SIZE) {
        batch.clear();
        const size_t end = std::min(tokens.size(), start + BATCH_SIZE);
        for (size_t index = start; index < end; index++) {
            batch.add(tokens[index], (llama_pos) index, 0, wantsLogits && index == tokens.size() - 1);
        }
        if (llama_process(context, LLAMA_PROCESS_TYPE_DECODE, batch.get()) != 0) return false;
    }
    return true;
}

static std::string string(JNIEnv * env, jstring value) {
    const char * characters = env->GetStringUTFChars(value, nullptr);
    std::string result(characters);
    env->ReleaseStringUTFChars(value, characters);
    return result;
}

static bool isCompleteUtf8(const std::string & text) {
    size_t index = 0;
    while (index < text.size()) {
        const unsigned char lead = text[index];
        const size_t length = lead < 0x80 ? 1 : (lead >> 5) == 0x6 ? 2 : (lead >> 4) == 0xE ? 3 : 4;
        if (index + length > text.size()) return false;
        index += length;
    }
    return true;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_v_island_home_Gemma_load(JNIEnv * env, jobject, jstring path, jfloat temperature, jfloat topP, jint topK) {
    llama_log_set(logToAndroid, nullptr);
    llama_backend_init();
    model = llama_model_load_from_file(string(env, path).c_str(), llama_model_default_params());
    if (!model) return false;
    llama_context_params parameters = llama_context_default_params();
    const int cores = (int) sysconf(_SC_NPROCESSORS_ONLN);
    parameters.n_ctx = CONTEXT_SIZE;
    parameters.n_batch = BATCH_SIZE;
    parameters.n_ubatch = BATCH_SIZE;
    parameters.n_threads = std::clamp(cores - 2, 2, 6);
    parameters.n_threads_batch = cores;
    context = llama_init_from_model(model, parameters);
    if (!context) {
        llama_model_free(model);
        model = nullptr;
        return false;
    }
    templates = common_chat_templates_init(model, "");
    sampling.temp = temperature;
    sampling.top_p = topP;
    sampling.top_k = topK;
    sampler = common_sampler_init(model, sampling);
    return true;
}

extern "C" JNIEXPORT void JNICALL
Java_com_v_island_home_Gemma_forget(JNIEnv * env, jobject, jstring instruction) {
    messages.clear();
    common_chat_msg system;
    system.role = "system";
    system.content = string(env, instruction);
    messages.push_back(system);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_v_island_home_Gemma_ask(JNIEnv * env, jobject, jstring question) {
    common_chat_msg user;
    user.role = "user";
    user.content = string(env, question);
    messages.push_back(user);
    common_chat_templates_inputs inputs;
    inputs.messages = messages;
    inputs.enable_thinking = false;
    const std::string prompt = common_chat_templates_apply(templates.get(), inputs).prompt.str();
    llama_tokens tokens = common_tokenize(context, prompt, true, true);
    if ((int) tokens.size() + ANSWER_LIMIT > CONTEXT_SIZE) {
        messages.erase(messages.begin() + 1, messages.end() - 1);
        inputs.messages = messages;
        tokens = common_tokenize(context, common_chat_templates_apply(templates.get(), inputs).prompt.str(), true, true);
    }
    size_t kept = 0;
    while (kept < decoded.size() && kept < tokens.size() - 1 && decoded[kept] == tokens[kept]) kept++;
    // Gemma 4's sliding-window layers cannot always drop a tail, and a refused trim left stale positions that garbled the next answer, so a refused trim starts the cache over.
    if (!llama_memory_seq_rm(llama_get_memory(context), 0, (llama_pos) kept, -1)) {
        llama_memory_clear(llama_get_memory(context), false);
        kept = 0;
    }
    common_sampler_reset(sampler);
    llama_perf_context_reset(context);
    pending.clear();
    answer.clear();
    generated = 0;
    const bool isDecoded = decode(tokens, kept, true);
    decoded = tokens;
    if (!isDecoded) {
        llama_memory_clear(llama_get_memory(context), false);
        decoded.clear();
    }
    return isDecoded;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_v_island_home_Gemma_next(JNIEnv * env, jobject) {
    const llama_token token = common_sampler_sample(sampler, context, -1);
    common_sampler_accept(sampler, token, true);
    const bool isEnd = llama_vocab_is_eog(llama_model_get_vocab(model), token) || ++generated >= ANSWER_LIMIT || (int) decoded.size() + 1 >= CONTEXT_SIZE;
    if (!isEnd) {
        common_batch batch(context);
        batch.add(token, (llama_pos) decoded.size(), 0, true);
        decoded.push_back(token);
        if (llama_process(context, LLAMA_PROCESS_TYPE_DECODE, batch.get()) == 0) {
            pending += common_token_to_piece(context, token, false);
            if (!isCompleteUtf8(pending)) return env->NewStringUTF("");
            answer += pending;
            jstring piece = env->NewStringUTF(pending.c_str());
            pending.clear();
            return piece;
        }
    }
    const llama_perf_context_data speed = llama_perf_context(context);
    __android_log_print(ANDROID_LOG_INFO, "IslandBubble", "Gemma speed: prompt %d tokens in %.0f ms (%.1f t/s), answer %d tokens in %.0f ms (%.1f t/s)",
        speed.n_p_eval, speed.t_p_eval_ms, speed.t_p_eval_ms > 0 ? speed.n_p_eval * 1000.0 / speed.t_p_eval_ms : 0.0,
        speed.n_eval, speed.t_eval_ms, speed.t_eval_ms > 0 ? speed.n_eval * 1000.0 / speed.t_eval_ms : 0.0);
    common_chat_msg reply;
    reply.role = "assistant";
    reply.content = answer;
    messages.push_back(reply);
    return nullptr;
}

extern "C" JNIEXPORT void JNICALL
Java_com_v_island_home_Gemma_unload(JNIEnv *, jobject) {
    messages.clear();
    decoded.clear();
    common_sampler_free(sampler);
    sampler = nullptr;
    templates.reset();
    llama_free(context);
    context = nullptr;
    llama_model_free(model);
    model = nullptr;
}
