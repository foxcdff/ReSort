ReSort Mobile Website
=====================

A small mobile-first website using the same dark green ReSort visual style.
It connects directly to the existing ReSort FastAPI backend. No framework or
extra package installation is required.

FILES
-----
index.html       Page structure
style.css        Responsive dark eco design
config.js        Backend address (change it here)
app.js           Image upload, API request, result and sorting tips
start_site.bat   Starts a local web server on Windows

BACKEND ADDRESS
----------------
Edit config.js and change only apiBaseUrl:

window.RESORT_CONFIG = {
  apiBaseUrl: "https://your-current-tunnel.trycloudflare.com"
};

Do not add /analyze or /health to the base URL.
The website adds those paths automatically.

IMPORTANT: Cloudflare Quick Tunnel addresses can change after the tunnel
is restarted. If the URL changes, update config.js. The website itself does
not need to be rebuilt.

START ON YOUR PC
----------------
1. Keep the ReSort FastAPI backend and Cloudflare Tunnel running.
2. Double-click start_site.bat.
3. Find your PC's local IPv4 address:
   - Open Command Prompt
   - Run: ipconfig
   - Find the IPv4 Address under your active Wi-Fi adapter
4. On a phone connected to the same Wi-Fi, open:
   http://YOUR-PC-IP:5500

Example: http://192.168.1.25:5500

If Windows Firewall asks, allow Python on private networks.
If the page does not open, check that the phone and PC use the same Wi-Fi
and that the server window is still running.

CORS REQUIREMENT
----------------
Browsers block cross-origin API requests unless the backend allows them.
Add the following to backend/main.py.

Near the imports:
    from fastapi.middleware.cors import CORSMiddleware

Immediately after:
    app = FastAPI(title="ReSort API")

Add:
    app.add_middleware(
        CORSMiddleware,
        allow_origins=["*"],
        allow_credentials=False,
        allow_methods=["*"],
        allow_headers=["*"],
    )

Then restart FastAPI. This permissive CORS setup is acceptable for a public
hackathon demo endpoint that does not use user accounts. For a production
deployment, restrict allow_origins to the exact website domain.

FEATURES
--------
- Mobile-friendly responsive layout
- Open camera or choose a photo from gallery
- JPG, PNG and WEBP validation; 10 MB maximum
- Sends the image to POST /analyze
- Displays category and model confidence
- Gives a basic sorting tip for all six model classes
- Checks GET /health and shows server connection status

LIMITATIONS
-----------
- Requires internet access to reach the Cloudflare tunnel.
- The home PC, FastAPI and Cloudflare Tunnel must remain running.
- The page currently does not save scan history or user accounts.
- AI results can be wrong; follow local recycling rules.
