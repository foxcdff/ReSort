const input = document.getElementById("image-input");
const dropzone = document.getElementById("dropzone");
const preview = document.getElementById("preview");
const uploadTitle = document.getElementById("upload-title");
const uploadSubtitle = document.getElementById("upload-subtitle");
const scanButton = document.getElementById("scan-button");
const buttonLabel = document.getElementById("button-label");
const errorBox = document.getElementById("error-box");
const resultCard = document.getElementById("result-card");
const connectionLabel = document.getElementById("connection-label");
const onlinePill = document.querySelector(".online-pill");

let selectedFile = null;

const materials = {
  cardboard: {
    name: "Cardboard",
    icon: "▤",
    description: "Paper-based packaging material.",
    tip: "Remove food and liquid residue and flatten the box. Place it in a paper and cardboard recycling bin."
  },
  glass: {
    name: "Glass",
    icon: "◉",
    description: "Glass-based material.",
    tip: "Rinse the container if possible. Sort caps and lids separately. Check whether your local recycling facility accepts glass."
  },
  metal: {
    name: "Metal",
    icon: "▣",
    description: "Metal-based material.",
    tip: "Empty and rinse the packaging. Metal cans can be slightly crushed if it is safe to do so."
  },
  paper: {
    name: "Paper",
    icon: "▤",
    description: "Paper-based material.",
    tip: "Keep paper clean and dry. Greasy, wet or heavily contaminated paper is usually not accepted for recycling."
  },
  plastic: {
    name: "Plastic",
    icon: "♻",
    description: "Plastic-based material.",
    tip: "Check the plastic identification code and local recycling rules. Empty and rinse the packaging before recycling."
  },
  trash: {
    name: "Mixed waste",
    icon: "↗",
    description: "The model classified this item as mixed waste.",
    tip: "If the material cannot be safely identified or recycled, place it in the appropriate general waste bin."
  }
};

function apiUrl() {
  const base = (window.RESORT_CONFIG?.apiBaseUrl || "").trim().replace(/\/+$/, "");
  return base ? `${base}/analyze` : "";
}

async function checkServer() {
  const base = (window.RESORT_CONFIG?.apiBaseUrl || "").trim().replace(/\/+$/, "");
  if (!base) {
    connectionLabel.textContent = "Server address missing";
    onlinePill.classList.add("offline");
    return;
  }

  try {
    const response = await fetch(`${base}/health`, { method: "GET" });
    if (!response.ok) throw new Error("API unavailable");

    const data = await response.json();
    if (data.status !== "healthy") throw new Error("Unexpected health response");

    connectionLabel.textContent = "Server online";
    onlinePill.classList.add("online");
  } catch {
    connectionLabel.textContent = "Server unavailable";
    onlinePill.classList.add("offline");
  }
}

function showError(message) {
  errorBox.textContent = message;
  errorBox.classList.add("show");
}

function clearError() {
  errorBox.textContent = "";
  errorBox.classList.remove("show");
}

input.addEventListener("change", () => {
  clearError();

  const file = input.files?.[0];
  if (!file) return;

  if (!["image/jpeg", "image/png", "image/webp"].includes(file.type)) {
    selectedFile = null;
    scanButton.disabled = true;
    showError("Only JPG, PNG and WEBP images are supported.");
    input.value = "";
    return;
  }

  if (file.size > 10 * 1024 * 1024) {
    selectedFile = null;
    scanButton.disabled = true;
    showError("File is too large. Maximum file size is 10 MB.");
    input.value = "";
    return;
  }

  selectedFile = file;
  preview.src = URL.createObjectURL(file);
  preview.onload = () => URL.revokeObjectURL(preview.src);
  dropzone.classList.add("has-image");
  uploadTitle.textContent = file.name;
  uploadSubtitle.textContent = "Tap to choose a different image";
  scanButton.disabled = false;
  resultCard.hidden = true;
});

scanButton.addEventListener("click", async () => {
  clearError();

  if (!selectedFile) return;

  const endpoint = apiUrl();

  if (!endpoint) {
    showError("API address is missing. Please check config.js.");
    return;
  }

  scanButton.disabled = true;
  buttonLabel.textContent = "Analyzing...";
  scanButton.classList.add("loading");

  const formData = new FormData();
  formData.append("image", selectedFile);

  try {
    const response = await fetch(endpoint, {
      method: "POST",
      body: formData
    });

    let data;

    try {
      data = await response.json();
    } catch {
      throw new Error("The server returned an invalid response.");
    }

    if (!response.ok) {
      throw new Error(data.detail || `Server error: ${response.status}`);
    }

    if (data.status !== "success" || !data.classification) {
      throw new Error("Could not retrieve the analysis result.");
    }

    showResult(data.classification);
  } catch (error) {
    const message = error instanceof TypeError
      ? "Could not connect to the server. Please check your internet connection and try again."
      : error.message;

    showError(message);
  } finally {
    scanButton.disabled = !selectedFile;
    buttonLabel.textContent = "Identify material";
    scanButton.classList.remove("loading");
  }
});

function showResult(classification) {
  const key = String(classification.category || "").toLowerCase();

  const material = materials[key] || {
    name: key || "Unknown",
    icon: "♻",
    description: "The ReSort AI model returned a category.",
    tip: "Check the product label and your local recycling guidelines."
  };

  const confidence = Math.max(
    0,
    Math.min(100, Number(classification.confidence) || 0)
  );

  document.getElementById("material-symbol").textContent = material.icon;
  document.getElementById("material-name").textContent = material.name;
  document.getElementById("material-description").textContent = material.description;
  document.getElementById("sorting-tip").textContent = material.tip;
  document.getElementById("confidence-value").textContent = `${confidence.toFixed(2)}%`;
  document.getElementById("confidence-bar").style.width = `${confidence}%`;

  resultCard.hidden = false;
  resultCard.scrollIntoView({ behavior: "smooth", block: "start" });
}

document.getElementById("scan-again").addEventListener("click", () => {
  input.value = "";
  selectedFile = null;
  preview.removeAttribute("src");
  dropzone.classList.remove("has-image");

  uploadTitle.textContent = "Upload an item photo";
  uploadSubtitle.textContent = "Tap to open your camera or gallery";

  scanButton.disabled = true;
  resultCard.hidden = true;
  clearError();

  window.scrollTo({ top: 0, behavior: "smooth" });
});

dropzone.addEventListener("dragover", event => {
  event.preventDefault();
  dropzone.classList.add("has-image");
});

dropzone.addEventListener("dragleave", () => {
  if (!selectedFile) dropzone.classList.remove("has-image");
});

dropzone.addEventListener("drop", event => {
  event.preventDefault();

  const file = event.dataTransfer.files?.[0];
  if (!file) return;

  const transfer = new DataTransfer();
  transfer.items.add(file);
  input.files = transfer.files;
  input.dispatchEvent(new Event("change"));
});

checkServer();
