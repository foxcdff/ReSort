
import tensorflow as tf
import numpy as np
from pathlib import Path

model_path = Path("models/resort_model.keras")
output_path = Path("models/resort_model.tflite")

print("Loading trained model...")
model = tf.keras.models.load_model(model_path, compile=False)

print("Converting to TensorFlow Lite...")
converter = tf.lite.TFLiteConverter.from_keras_model(model)
tflite_model = converter.convert()

output_path.write_bytes(tflite_model)

print(f"\nModel saved: {output_path}")
print(f"File size: {len(tflite_model) / 1024 / 1024:.2f} MB")

print("\nChecking model...")
interpreter = tf.lite.Interpreter(model_path=str(output_path))
interpreter.allocate_tensors()

input_details = interpreter.get_input_details()
output_details = interpreter.get_output_details()

print("Input shape:", input_details[0]["shape"])
print("Input type:", input_details[0]["dtype"])
print("Output shape:", output_details[0]["shape"])

test_input = np.random.uniform(
    0, 255,
    size=input_details[0]["shape"]
).astype(input_details[0]["dtype"])

interpreter.set_tensor(input_details[0]["index"], test_input)
interpreter.invoke()

result = interpreter.get_tensor(output_details[0]["index"])[0]

print("\nTest prediction:", result)
print("Predicted class index:", int(np.argmax(result)))
print("\nConversion and test completed!")
