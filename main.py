
from fastapi import FastAPI, UploadFile, File, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles
from fastapi.responses import FileResponse
from pathlib import Path

from backend.classifier import classify_image


BASE_DIR = Path(__file__).resolve().parent
WEBSITE_DIR = BASE_DIR / "website" / "ReSort_Mobile_Website"

app = FastAPI(title="ReSort API")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.get("/")
def home():
    return FileResponse(WEBSITE_DIR / "index.html")


@app.get("/health")
def health():
    return {"status": "healthy"}


@app.post("/analyze")
async def analyze(image: UploadFile = File(...)):
    if image.content_type not in [
        "image/jpeg",
        "image/png",
        "image/webp"
    ]:
        raise HTTPException(
            status_code=400,
            detail="Unsupported image format"
        )

    data = await image.read()

    if len(data) > 10 * 1024 * 1024:
        raise HTTPException(
            status_code=413,
            detail="Image is too large"
        )

    try:
        result = classify_image(data)
    except Exception as error:
        print("Classification error:", error)
        raise HTTPException(
            status_code=400,
            detail="Could not analyze image"
        )

    return {
        "status": "success",
        "filename": image.filename,
        "classification": result
    }


app.mount(
    "/",
    StaticFiles(directory=WEBSITE_DIR),
    name="website"
)

