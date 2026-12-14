# ReSort ♻️

**Scan before you throw. AI-assisted waste sorting, right where the decision happens.**

ReSort is a hackathon prototype that helps people identify common waste materials and make a more informed sorting decision. A user opens the mobile website (for example, from a QR code placed beside a recycling station), takes or uploads a photo, and receives a predicted material category, model confidence, and basic sorting guidance.

Built for **Arbiter Hacks V1 — Rethinking Waste**.

## The problem

People often have to decide how to sort an item at the exact moment they are about to throw it away. Uncertainty about materials and recycling rules can lead to recyclable items being discarded or the wrong items contaminating a recycling stream.

ReSort aims to make that decision easier by putting simple image-based guidance close to the bin. The intended experience is: **scan a QR code, photograph the item, get a category, check the local rules, and sort it.**

## What the prototype does

- Mobile-first website: open it in a phone browser; no app installation is required.
- Image input: take a photo or choose an image from the gallery.
- AI classification: predicts one of six waste categories.
- Sorting guidance: shows a short recommendation for the predicted category.
- Android companion app: includes camera/gallery scanning and a local scan history.
- Shared backend: the website and Android app use the same FastAPI image-analysis endpoint.

The QR-based station entry point is the intended deployment flow. The current prototype website can be opened directly; station-specific QR provisioning and bin-rule configuration are future work.

## Supported categories

| Model class | Typical examples |
|---|---|
| Cardboard | Boxes and cardboard packaging |
| Glass | Glass bottles and containers |
| Metal | Cans and other metal packaging |
| Paper | Paper products |
| Plastic | Plastic bottles and packaging |
| Trash | General waste / items outside the other classes |

The model predicts a material category; it does **not** determine whether a particular item is accepted by every local recycling program. Actual bin assignments differ by location. Always follow the rules posted at the collection point.

## How it works

```text
Mobile website (phone browser)       Android app
             |                            |
             +---------- image ------------+
                          |
                          v
                   FastAPI backend
                     POST /analyze
                          |
                          v
                 Pillow image handling
                    RGB, 224 x 224
                          |
                          v
              Python classifier wrapper
                          |
                          v
              TensorFlow Lite C++ engine
                          |
                          v
                 ReSort TFLite model
                          |
                          v
             category + confidence score
                          |
               +----------+----------+
               |                     |
          Website result        Android result
          and sorting tip       and local history
```

The deployed inference path uses a TensorFlow Lite model and a small C++ runner. The Python backend preprocesses the uploaded image and passes its pixel data to that runner. The model includes its own rescaling layer, so the classifier sends RGB pixel values as float32 without dividing them by 255.

## Technology

- **Android:** Kotlin, Jetpack Compose, CameraX, OkHttp, Coil
- **Website:** HTML, CSS, JavaScript
- **API:** Python, FastAPI, Uvicorn
- **Inference:** TensorFlow Lite, C++, NumPy, Pillow
- **Deployment prototype:** Raspberry Pi 3B (32-bit ARM) and Cloudflare Quick Tunnel

## Repository layout

```text
ReSort/
├── app/                              # Android application
├── backend/
│   ├── classifier.py                 # Python wrapper for TFLite C++ runner
│   ├── main.py                       # Backend-only API version
│   ├── requirements.txt              # Python runtime dependencies
│   ├── resort_engine.cpp             # C++ TensorFlow Lite runner source
│   ├── resort_engine                 # Built Linux ARM executable
│   └── models/
│       ├── classes.json              # Runtime class labels
│       ├── resort_model.tflite       # Runtime inference model
│       └── resort_model.keras        # Keras source model
├── website/
│   └── ReSort_Mobile_Website/        # Mobile-first web client
├── main.py                           # API serving the website and /analyze
└── README.md
```

The root-level `main.py` is the application entry point used to serve the website and API together. It imports the classifier from `backend/classifier.py`.

## Run the server on Raspberry Pi

The checked-in `resort_engine` executable is built for Linux ARM and is intended for the Raspberry Pi deployment. It is **not** a Windows executable.

### 1. Install system packages

On Raspberry Pi OS, install a C++ compiler, Python virtual-environment support, and the TensorFlow Lite development library:

```bash
sudo apt update
sudo apt install -y g++ python3-venv libtensorflow-lite-dev
```

### 2. Clone the repository and install Python dependencies

```bash
git clone https://github.com/foxcdff/ReSort.git
cd ReSort
python3 -m venv --system-site-packages .venv
source .venv/bin/activate
python -m pip install -r backend/requirements.txt
```

### 3. Build the inference runner

```bash
cd backend
g++ -O3 -std=c++17 resort_engine.cpp -o resort_engine -ltensorflow-lite
cd ..
```

### 4. Start the application

Run this command from the repository root:

```bash
python -m uvicorn main:app --host 0.0.0.0 --port 8000
```

Then open `http://<raspberry-pi-ip>:8000` on a device connected to the same network. Check the API with:

- `GET /health` — server health
- `POST /analyze` — image classification; send an image as multipart form field `image`

The backend accepts JPEG, PNG, and WEBP images up to 10 MB.

### Public demo access

The current prototype has been exposed through a Cloudflare Quick Tunnel. Quick Tunnel addresses are temporary and can change when the tunnel restarts. A stable public URL requires a persistent tunnel or a hosted deployment. Do not treat a temporary tunnel URL as a permanent project endpoint.

## Android app configuration

The Android app reads its API endpoint from the Gradle `RESORT_API_URL` build configuration field. Set the property in the local, untracked `local.properties` file:

```properties
RESORT_API_URL=https://YOUR_PUBLIC_HOST/analyze
```

Use a reachable server address ending in `/analyze`. The repository's `.gitignore` excludes `local.properties`; do not commit machine-specific configuration or temporary private endpoints.

## Waste impact and how to measure it

ReSort is designed to reduce uncertainty at the point of disposal. The prototype can help measure engagement and the kinds of items people ask about, but a scan or a model prediction alone does not prove that an item was recycled.

A pilot at a collection point could track:

1. QR visits and completed scans.
2. Counts of predicted categories and low-confidence results.
3. User feedback on whether the recommendation was useful.
4. A before-and-after contamination audit of collected recycling.
5. Verified mass diverted to recycling, but only where actual weighing or collection data is available.

These measurements would help evaluate whether the guidance improves sorting behaviour rather than relying on scan counts alone.

## Current limitations

- The model has six broad classes; it does not identify every material, composite, or hazardous item.
- Predictions can be wrong, especially for unusual objects, poor lighting, cluttered backgrounds, or images unlike the training data.
- Sorting advice is generic. The prototype does not yet map each category to the exact compartments at a specific station.
- The QR-based station workflow and station-specific recycling rules are planned extensions, not a claim of a fully deployed network.
- The current public demo depends on the Raspberry Pi and its temporary tunnel remaining online.

## Roadmap

- Configure station-specific rules and map model classes to the actual bins at each location.
- Add confidence thresholds and a clear “not sure” path.
- Test with varied real-world photos and conduct a field pilot.
- Add privacy-conscious, aggregate scan analytics and user feedback.
- Move from a temporary tunnel to stable hosting.
- Expand language support and material coverage.

---

**ReSort — Small actions. Cleaner future.**
