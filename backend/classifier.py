
import json
import numpy as np
import tensorflow as tf
from PIL import Image
from io import BytesIO

model = tf.keras.models.load_model("models/resort_model.keras")

with open("classes.json", "r") as file:
    classes = json.load(file)


def classify_image(image_data):
    image = Image.open(BytesIO(image_data)).convert("RGB")
    image = image.resize((224, 224))

    image = np.array(image)
    image = np.expand_dims(image, axis=0)

    predictions = model.predict(image, verbose=0)[0]

    index = int(np.argmax(predictions))
    category = classes[index]
    confidence = float(predictions[index])

    return {
        "category": category,
        "confidence": round(confidence * 100, 2)
    }
