
#include <iostream>
#include <memory>
#include <vector>

#include "tensorflow/lite/interpreter.h"
#include "tensorflow/lite/interpreter_builder.h"
#include "tensorflow/lite/kernels/register.h"
#include "tensorflow/lite/model.h"

int main(int argc, char* argv[]) {
    if (argc < 2) {
        std::cerr << "Model path is required\n";
        return 1;
    }

    auto model = tflite::FlatBufferModel::BuildFromFile(argv[1]);

    if (!model) {
        std::cerr << "Failed to load model\n";
        return 1;
    }

    tflite::ops::builtin::BuiltinOpResolver resolver;
    std::unique_ptr<tflite::Interpreter> interpreter;

    tflite::InterpreterBuilder(*model, resolver)(&interpreter);

    if (!interpreter) {
        std::cerr << "Failed to create interpreter\n";
        return 1;
    }

    if (interpreter->AllocateTensors() != kTfLiteOk) {
        std::cerr << "Failed to allocate tensors\n";
        return 1;
    }

    TfLiteTensor* input = interpreter->input_tensor(0);

    if (input->type != kTfLiteFloat32) {
        std::cerr << "Model input is not float32\n";
        return 1;
    }

    size_t count = input->bytes / sizeof(float);
    std::vector<float> image(count);

    std::cin.read(
        reinterpret_cast<char*>(image.data()),
        image.size() * sizeof(float)
    );

    if (std::cin.gcount() != static_cast<std::streamsize>(
            image.size() * sizeof(float))) {
        std::cerr << "Invalid image data\n";
        return 1;
    }

    std::copy(
        image.begin(),
        image.end(),
        input->data.f
    );

    if (interpreter->Invoke() != kTfLiteOk) {
        std::cerr << "Model inference failed\n";
        return 1;
    }

    const TfLiteTensor* output = interpreter->output_tensor(0);

    for (int i = 0; i < output->dims->data[1]; i++) {
        if (i > 0) std::cout << " ";
        std::cout << output->data.f[i];
    }

    std::cout << std::endl;

    return 0;
}

