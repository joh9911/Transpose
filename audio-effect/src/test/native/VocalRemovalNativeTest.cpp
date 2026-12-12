// Host tests exercise the production JNI implementation with memory-only JNI buffers.
#include <iostream>
#include <stdexcept>
#include <random>
#include "../../main/cpp/VocalRemovalNative.cpp"

struct Buffer { void* data; jlong size; };
static void require(bool condition, const char* message) {
    if (!condition) throw std::runtime_error(message);
}
static JNIEnv makeEnv() {
    static JNINativeInterface_ table{};
    table.GetDirectBufferAddress = [](JNIEnv*, jobject b) { return reinterpret_cast<Buffer*>(b)->data; };
    table.GetDirectBufferCapacity = [](JNIEnv*, jobject b) { return reinterpret_cast<Buffer*>(b)->size; };
    table.GetArrayLength = [](JNIEnv*, jarray b) { return static_cast<jsize>(reinterpret_cast<Buffer*>(b)->size); };
    table.GetByteArrayElements = [](JNIEnv*, jbyteArray b, jboolean*) { return static_cast<jbyte*>(reinterpret_cast<Buffer*>(b)->data); };
    table.ReleaseByteArrayElements = [](JNIEnv*, jbyteArray, jbyte*, jint) {};
    return JNIEnv{&table};
}
static jobject obj(Buffer& b) { return reinterpret_cast<jobject>(&b); }
static jbyteArray arr(Buffer& b) { return reinterpret_cast<jbyteArray>(&b); }

static void testSignal(int channels, bool filter, bool vocalOnly, float wet, float vocalFraction) {
    constexpr int frames = 32, samples = 37888, offset = 6656, interval = 24576;
    VocalRemovalStftEngine engine(44100, 6144, 1024, 2048);
    JNIEnv env = makeEnv();
    std::vector<int16_t> pcm(samples * channels), output(interval * channels);
    for (int s = 0; s < samples; ++s) {
        for (int c = 0; c < channels; ++c) {
            // FFT-bin-aligned tones: in-band instrument plus out-of-model-band cymbal analogue.
            const double phase = 2.0 * 3.141592653589793 * s / 6144;
            pcm[s * channels + c] = static_cast<int16_t>(5000 * sin(128 * phase + c) + 6000 * sin(2560 * phase + c));
        }
    }
    std::vector<float> real(channels * 2048 * frames), imag(real.size());
    std::vector<float> vocals(real.size(), 0), vocalsImag(real.size(), 0);
    Buffer input{pcm.data(), static_cast<jlong>(pcm.size() * 2)};
    Buffer r{real.data(), static_cast<jlong>(real.size() * 4)}, i{imag.data(), r.size};
    Buffer vr{vocals.data(), r.size}, vi{vocalsImag.data(), r.size};
    Buffer out{output.data(), static_cast<jlong>(output.size() * 2)};
    const auto handle = reinterpret_cast<jlong>(&engine);
    require(Java_com_example_media_audio_VocalRemovalProcessor_nativeComputeStft(
        &env, nullptr, handle, obj(input), samples, obj(r), obj(i), channels) == frames, "STFT failed");
    for (size_t n = 0; n < real.size(); ++n) {
        vocals[n] = real[n] * vocalFraction;
        vocalsImag[n] = imag[n] * vocalFraction;
    }
    if (filter && !vocalOnly) {
        require(Java_com_example_media_audio_VocalRemovalProcessor_nativeApplyVocalConfidenceFilter(
            &env, nullptr, handle, obj(r), obj(i), obj(vr), obj(vi), frames, channels,
            1, .36f, .72f, .28f, 150, 6500), "filter failed");
    }
    require(Java_com_example_media_audio_VocalRemovalProcessor_nativeComputeIstftInterval(
        &env, nullptr, handle, obj(vr), obj(vi), arr(input), arr(out), frames, channels,
        offset, interval, offset * channels * 2, wet, 1, true,
        false, vocalOnly) == interval, "interval failed");
    int maxError = 0;
    for (int s = 0; s < interval * channels; ++s) {
        const int sampleIndex = offset + s / channels;
        const int channel = s % channels;
        const double low = 5000 * sin(128 * 2.0 * 3.141592653589793 * sampleIndex / 6144 + channel);
        const float strength = std::clamp((vocalFraction * vocalFraction - .36f * .36f) /
                                         (.72f * .72f - .36f * .36f), 0.f, 1.f);
        const float remaining = (1 - vocalFraction) * (filter ? 1 - .28f * strength : 1);
        const double dry = pcm[offset * channels + s];
        const double target = vocalOnly ? low * vocalFraction : dry - low * (1 - remaining);
        const int expected = static_cast<int>(std::clamp(dry * (1 - wet) + target * wet, -32768.0, 32767.0));
        maxError = std::max(maxError, std::abs(static_cast<int>(output[s]) - expected));
    }
    std::cout << "signal channels=" << channels << " filter=" << filter << " vocalOnly=" << vocalOnly
              << " wet=" << wet << " vocalFraction=" << vocalFraction << " maxPcmError=" << maxError << '\n';
    // The analytic oracle uses an ideal sine; the input is PCM16-quantized.
    // Large synthetic estimates amplify that input quantization by vocalFraction.
    require(maxError <= 3 + static_cast<int>(std::ceil(vocalFraction)),
            "separation damaged expected instrumental/high-frequency input");
}

static void testNormalization() {
    VocalRemovalStftEngine engine(44100, 6144, 1024, 2048);
    for (int frames : {32, 32, 16, 32}) {
        std::vector<float> real(2 * 2048 * frames, 0.25f), imag(real.size(), 0);
        require(renderIstftToInterleaved(&engine, real.data(), imag.data(), frames, 2), "render failed");
        std::vector<float> expected((frames - 1) * 1024 + 6144, 0);
        for (int t = 0; t < frames; ++t) for (int i = 0; i < 6144; ++i)
            expected[t * 1024 + i] += engine.synthesisWindow[i] * engine.synthesisWindow[i];
        require(expected == engine.normalization, "cached normalization changed overlap weights");
        const auto first = engine.outputInterleaved;
        require(renderIstftToInterleaved(&engine, real.data(), imag.data(), frames, 2), "repeat failed");
        require(first == engine.outputInterleaved, "repeat render changed output");
    }
    std::cout << "PASS: normalization repeat and shape change\n";
}

static void testModel(const char* path, const char* profilePrefix) {
    MdxModelEngine engine;
    require(engine.init(path, 1, 2048, 4), "model init failed");
    std::mt19937 rng(42);
    std::uniform_real_distribution<float> sample(-1, 1);
    for (int frames : {32, 64, 32}) {
        const size_t count = 4 * 2048 * frames;
        std::vector<float> input(count), output(count), movedOutput(count);
        for (int repeat = 0; repeat < 3; ++repeat) {
            for (auto& v : input) v = sample(rng);
            const int64_t shape[] = {1, 4, 2048, frames};
            OrtValue *in = nullptr, *out = nullptr;
            auto status = engine.api->CreateTensorWithDataAsOrtValue(engine.memoryInfo,
                input.data(), count * sizeof(float), shape, 4, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in);
            require(status == nullptr, "reference input failed");
            const char* inName = engine.inputName.c_str();
            const char* outName = engine.outputName.c_str();
            status = engine.api->Run(engine.session, nullptr, &inName, &in, 1, &outName, 1, &out);
            require(status == nullptr, "reference inference failed");
            float* reference = nullptr;
            require(engine.api->GetTensorMutableData(out, reinterpret_cast<void**>(&reference)) == nullptr,
                "reference output failed");
            float* destination = repeat == 2 ? movedOutput.data() : output.data();
            require(engine.run(input.data(), destination, frames), "preallocated inference failed");
            float maxError = 0;
            for (size_t i = 0; i < count; ++i) {
                require(std::isfinite(destination[i]), "nonfinite model output");
                maxError = std::max(maxError, std::abs(destination[i] - reference[i]));
            }
            std::cout << "model frames=" << frames << " repeat=" << repeat << " maxError=" << maxError << '\n';
            require(maxError <= 1e-5f, "preallocation changed model output");
            engine.api->ReleaseValue(in);
            engine.api->ReleaseValue(out);
        }
    }
    engine.release();
    engine.release();
    require(engine.init(path, 1, 2048, 4, profilePrefix), "model reload failed");
    std::vector<float> input(4 * 2048 * 32), output(input.size());
    require(engine.run(input.data(), output.data(), 32), "inference after reload failed");
    MdxModelEngine fixed;
    require(fixed.init(path, 1, 2048, 4, nullptr, 32), "fixed-shape session init failed");
    std::vector<float> specialized(output.size());
    for (auto& value : input) value = sample(rng);
    require(engine.run(input.data(), output.data(), 32), "dynamic reference failed");
    require(fixed.run(input.data(), specialized.data(), 32), "fixed-shape inference failed");
    float fixedError = 0;
    for (size_t i = 0; i < output.size(); ++i) fixedError = std::max(fixedError, std::abs(output[i] - specialized[i]));
    require(fixedError <= 1e-5f, "fixed-shape session changed output");
    std::cout << "PASS: fixed-shape CPU parity maxError=" << fixedError << '\n';
    std::cout << "PASS: model parity, buffer relocation, shape change, release/reload\n";
}

int main(int argc, char** argv) {
    try {
        for (int channels : {1, 2}) for (bool filter : {false, true})
            for (bool vocalOnly : {false, true}) for (float wet : {0.f, .5f, 1.f})
                for (float fraction : {0.f, .5f, 1.f, 8.f})
                    testSignal(channels, filter, vocalOnly, wet, fraction);
        std::cout << "PASS: signal preservation\n";
        testNormalization();
        if (argc > 1) testModel(argv[1], argc > 2 ? argv[2] : nullptr);
        return 0;
    } catch (const std::exception& e) {
        std::cerr << "FAIL: " << e.what() << '\n';
        return 1;
    }
}
