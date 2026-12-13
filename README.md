# ReSort ♻️

**AI-powered waste classification and recycling companion**

ReSort is an Android application that helps people identify everyday waste and make more informed recycling decisions. Take a photo or choose one from the gallery, and the app sends it to an AI-powered backend that predicts its material category and confidence score.

> Built for **Arbiter Hacks V1 — Rethinking Waste**.

## Features

- **AI waste recognition** — image classification with a trained MobileNetV2 model.
- **Camera scanner** — capture an item directly in the Android app.
- **Gallery scanning** — analyze an existing image.
- **Recycling guidance** — practical sorting information for recognized materials.
- **Scan history** — revisit previous results and their image previews.
- **Personal statistics** — view total scans and material distribution.
- **Recycling locations** — search for nearby recycling points using Google Maps.

## Supported categories

| Category | Examples |
|---|---|
| Cardboard | Boxes and cardboard packaging |
| Glass | Bottles and glass containers |
| Metal | Cans and metal objects |
| Paper | Paper products |
| Plastic | Plastic bottles and packaging |
| Trash | General / non-recyclable waste |

The classifier currently predicts one of these six classes. Its output is an image-based prediction, not a guarantee that an item is accepted by a particular local recycling facility.

## Model

The image classifier is based on **MobileNetV2** and was trained using the **TrashNet** dataset.

- Input size: 224 × 224 pixels
- Classes: 6
- Validation accuracy: **85.74%**

Validation accuracy is a result on the validation split; real-world performance can vary with lighting, camera quality, backgrounds, and objects that differ from the training data.

## Architecture

```text
Android app (Kotlin + Jetpack Compose)
             |
             | HTTPS image upload
             v
       FastAPI backend
             |
             v
   Image preprocessing (Pillow)
             |
             v
   MobileNetV2 (TensorFlow/Keras)
             |
             v
  Category + confidence response
             |
             v
      Android result UI
```

### Technology stack

**Android**
- Kotlin
- Jetpack Compose
- CameraX
- OkHttp
- Coil

**Backend and machine learning**
- Python
- FastAPI
- TensorFlow / Keras
- Pillow
- NumPy

## Repository structure

The intended repository layout is:

```text
ReSort/
├── app/                    # Android application
├── backend/
│   ├── main.py             # FastAPI endpoints
│   ├── classifier.py       # Model inference
│   ├── classes.json        # Class labels
│   └── models/
│       └── resort_model.keras
├── README.md
└── .gitignore
```

The repository is being prepared. Paths and files may change as the project is finalized.

## Run the backend locally

1. Install Python 3.10 or newer.
2. Open a terminal in the `backend/` directory.
3. Create and activate a virtual environment:

   ```bash
   py -m venv .venv
   .venv\\Scripts\\activate
   ```

4. Install the backend dependencies (the `requirements.txt` file will be included with the backend):

   ```bash
   py -m pip install -r requirements.txt
   ```

5. Ensure the trained model exists at `backend/models/resort_model.keras` and `classes.json` is in the backend directory.
6. Start the API:

   ```bash
   py -m uvicorn main:app --host 0.0.0.0 --port 8000
   ```

7. Open the interactive API documentation at [http://localhost:8000/docs](http://localhost:8000/docs).

The Android app must be configured with the reachable backend `/analyze` endpoint. Do not commit private credentials, local machine paths, or temporary tunnel URLs.

## Waste problem and intended impact

Incorrect sorting can contaminate recyclable material and make recovery more difficult. ReSort aims to reduce the knowledge barrier at the moment someone needs to decide how to sort an item: identify the material, show a clear category, and provide practical guidance.

Potential impact will be evaluated through:
- number of completed scans;
- distribution of predicted material categories;
- repeat usage and engagement;
- user feedback on whether the guidance helped them sort correctly.

Scan counts alone do not prove that waste was recycled. A future version could measure verified recycling outcomes through partnerships with local collection points or user-confirmed drop-offs.

## Roadmap

- [ ] Expand the dataset with more diverse real-world images.
- [ ] Improve robustness across lighting, backgrounds, and camera conditions.
- [ ] Add more detailed material subcategories.
- [ ] Integrate verified local recycling facility data.
- [ ] Add multilingual guidance.
- [ ] Track user-confirmed recycling outcomes.
- [ ] Deploy the backend to a stable public hosting platform.

## Project status

This is a hackathon prototype. Predictions and recycling guidance are intended to support everyday decisions and should be checked against local recycling rules.

---

**ReSort — Give waste another life.**
