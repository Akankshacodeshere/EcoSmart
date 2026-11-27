# EcoSmart – Adaptive Traffic Signal Prototype (Full-Stack Package)

EcoSmart is an adaptive traffic signal system designed to reduce idling, cut CO₂ emissions, and give priority clearance to emergency vehicles using existing junction infrastructure.

## Folder Structure

```text
ecosmart-prototype/
├── README.md
├── frontend/
│   ├── index.html          # Full interactive UI + live Fixed vs EcoSmart simulation + CSV export + Backend sync
│   └── standalone.html     # Original standalone single-file HTML/CSS/JS prototype
├── backend/
│   ├── run.sh              # One-command compile & launch script (macOS / Linux)
│   ├── run.bat             # One-command compile & launch script (Windows)
│   └── src/main/java/com/ecosmart/
│       ├── EcoSmartServer.java     # Zero-dependency Java HTTP REST API & static file server (port 8080)
│       ├── SignalController.java   # Adaptive signal timing & emergency preemption algorithm
│       └── SignalDecision.java     # Signal phase decision model
├── data/
│   ├── traffic_scenarios.csv           # Configurable traffic arrival rates & timing parameters
│   ├── junction_telemetry_sample.csv   # Sample simulation & emission telemetry dataset
│   └── pilot_requests.csv              # Stores pilot requests submitted from the web UI
└── docs/
    └── project_overview.md             # Project pitch & SDG alignment summary
```

## Quick Start

### Option 1: Run Full-Stack (Java Backend + Frontend + CSV Persistence)
Requires **Java 11+** (no Maven or Gradle needed):
```bash
cd backend
chmod +x run.sh
./run.sh        # On Windows, run: run.bat
```
Then open **http://localhost:8080/** in your browser.
- The top-right badge in the simulation panel will turn green (`● Java Backend Connected`).
- Submitting the **Request a pilot** form writes directly to `data/pilot_requests.csv`.
- Clicking **⬇ Export Telemetry CSV** downloads live simulation metrics from your session.

### Option 2: Run Frontend Only (Zero Setup)
Simply double-click `frontend/index.html` or `frontend/standalone.html` in any modern browser.
