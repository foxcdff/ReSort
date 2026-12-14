
import json
import subprocess
from pathlib import Path
from io import BytesIO

import numpy as np
from PIL import Image


BASE_DIR = Path(__file__).resolve().parent
MODEL_PATH = BASE_DIR / "models" / "resort_model.tflite"
CLASSES_PATH = BASE_DIR / "models" / "classes.json"
ENGINE_PATH = BASE_DIR / "resort_engine"


with open(CLASSES_PATH, "r") as file:
    classes = json.load(file)


def classify_image(image_data):
    image = Image.open(BytesIO(image_data)).convert("RGB")
    image = image.resize((224, 224))

    image_array = np.asarray(image, dtype=np.float32)

    result = subprocess.run(
        [str(ENGINE_PATH), str(MODEL_PATH)],
        input=image_array.tobytes(),
        capture_output=True,
        timeout=120
    )

    if result.returncode != 0:
        error = result.stderr.decode(errors="replace")
        raise RuntimeError(error or "Model inference failed")

    predictions = np.fromstring(
        result.stdout.decode().strip(),
        sep=" "
    )

    if len(predictions) != len(classes):
        raise RuntimeError("Invalid model output")

    index = int(np.argmax(predictions))

    return {
        "category": classes[index],
        "confidence": round(float(predictions[index]) * 100, 2)
    }

