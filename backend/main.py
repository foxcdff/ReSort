
from fastapi import FastAPI, UploadFile, File, HTTPException
from classifier import classify_image

app = FastAPI(title="ReSort API")


@app.get("/")
def home():
    return {
        "message": "ReSort API is running",
        "status": "ok"
    }


@app.get("/health")
def health():
    return {"status": "healthy"}


@app.post("/analyze")
async def analyze(image: UploadFile = File(...)):
    if image.content_type not in ["image/jpeg", "image/png", "image/webp"]:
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
    except Exception:
        raise HTTPException(
            status_code=400,
            detail="Could not analyze image"
        )

    return {
        "status": "success",
        "filename": image.filename,
        "classification": result
    }
