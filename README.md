<div align="center">

<img src="assets/solarsense-logo.jpg" alt="SolarSense Logo" width="132" />

# SolarSense

**Condition-Driven Solar PV Cleaning Decision & Energy Loss Management System**

*IoT Telemetry · Real-Time Energy & Financial Loss Analytics · Automated Water Spray & Motor Wiper Control*

<p>
  <img src="https://img.shields.io/badge/Java-21-1f2933?style=flat-square&logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring_Boot-3.4.4-2e6f40?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot 3.4.4" />
  <img src="https://img.shields.io/badge/MySQL-8.x-1f2933?style=flat-square&logo=mysql&logoColor=white" alt="MySQL" />
  <img src="https://img.shields.io/badge/Thymeleaf-MVC-2e6f40?style=flat-square&logo=thymeleaf&logoColor=white" alt="Thymeleaf" />
  <img src="https://img.shields.io/badge/Chart.js-4.4-1f2933?style=flat-square&logo=chartdotjs&logoColor=white" alt="Chart.js" />
  <img src="https://img.shields.io/badge/ESP32-MicroPython-2e6f40?style=flat-square&logo=espressif&logoColor=white" alt="ESP32 MicroPython" />
  <img src="https://img.shields.io/badge/Wokwi-IoT_Sim-1f2933?style=flat-square&logo=micropython&logoColor=white" alt="Wokwi Simulator" />
</p>

<br />

<img src="assets/solarsense-banner.jpg" alt="SolarSense System Architecture Banner" width="880" />

</div>

---

> [!NOTE]
> **Rule-Based Intelligent Decision Engine:** All cleaning recommendations and automated cleaning triggers are computed by a deterministic, configurable rule engine (`CleaningDecisionService`) evaluating irradiance, rainfall, power loss persistence, dust level, and cost-benefit recovery — not a trained machine learning model or external AI API.

---

## Key Features

| Module | Capabilities |
|---|---|
| **Live Telemetry & Connectivity** | Receives ESP32 readings every 10 seconds via authenticated `POST /api/telemetry`, persists to MySQL, and tracks Online/Offline status (30s window). |
| **Energy & Financial Loss Engine** | Calculates Actual vs. Temperature-Adjusted Expected Power, Power Loss (W & %), interval-bounded Energy Loss (kWh), and Financial Loss (₹). |
| **Intelligent Cleaning Decision** | Evaluates sunlight (`≥ 200 W/m²`), rainfall, 3-reading persistence, low-dust fault detection, and recovery value vs. ₹20 cleaning cost. |
| **Auto Water Spray & Motor Wiper** | Automatically queues `RESET_DUST` when sustained low power with dust is detected; ESP32 activates Water Spray (`GPIO 26`) + Motor Wiper (`GPIO 13`). |
| **Responsive PC & Mobile Web App** | Industrial white/charcoal/green UI with live 10s Chart.js updates, stacked mobile tables, mobile bottom tab navigation, date-filtered history, and cleaning logs. |

---

## System Architecture & Auto-Cleaning Flow

```mermaid
flowchart LR
    ESP["Wokwi ESP32 (MicroPython)"] -->|"POST /api/telemetry (X-API-Key)"| API["TelemetryController"]
    API --> SVC["SensorService (Loss Math)"]
    SVC --> DB[("MySQL: solarsense_db")]
    SVC --> ENG["CleaningDecisionService"]
    ENG -->|"Loss > 10% x3 & Dust >= 10% & ROI >= Rs.20"| AUTO["Queue RESET_DUST + Log CleaningRecord"]
    ESP -->|"GET /api/device/command"| CMD["Device Command Queue"]
    AUTO --> CMD
    CMD -->|"Activate Water Spray (GPIO 26) & Wiper Servo (GPIO 13)"| ESP
    ESP -->|"POST /api/device/command/ack"| CMD
    DB --> UI["Thymeleaf + Chart.js Web App"]
```

---

## Technology Stack

| Layer | Technology |
|---|---|
| **Backend** | Java 21, Spring Boot 3.4.4, Spring MVC, Spring Data JPA, Bean Validation, Lombok |
| **Frontend** | Thymeleaf, Semantic HTML5, Plain CSS (responsive desktop + mobile), Vanilla JS, Chart.js 4.4 |
| **Database** | MySQL (`solarsense_db` — `sensor_data` and `cleaning_record` tables) |
| **IoT Simulation** | Wokwi ESP32 DevKit v1 running MicroPython (`wokwi/main.py`, `wokwi/diagram.json`) |
| **Build & Test** | Maven Wrapper (`mvnw.cmd`), JUnit 5, Mockito, Spring MockMvc |

---

## Wokwi ESP32 Hardware & Simulation

The Wokwi project in [`wokwi/`](wokwi/) simulates a **100 W** solar PV module without physical sensors and drives simulated cleaning actuators:

| Component | ESP32 Pin | Purpose |
|---|---|---|
| **Status LED (Onboard)** | `GPIO 2` | Blinks during telemetry transmission & command polling |
| **Water Spray Pump (Blue LED + 220Ω)** | `GPIO 26` (`D26`) | Activates pre-soak and continuous spray during wiper sweeps |
| **Motor Wiper (Servo Motor, 50 Hz PWM)** | `GPIO 13` (`D13`) | Sweeps `15° ↔ 165°` 3 times with spray + 1 dry finish wipe |

### Simulated Scenarios (`wokwi/main.py`)
1. **Normal Condition** — Clean panel (`1–4%` dust), strong irradiance (`840–920 W/m²`)
2. **Dust Accumulation** — Gradual dust buildup (`up to 40%`), proportionally reducing output power
3. **High Temperature** — Panel heat (`52–59 °C`) demonstrating temperature derating
4. **Low Sunlight** — Irradiance below `200 W/m²` pausing cleaning assessment
5. **Rainfall** — `rainDetected = true` postponing manual/auto cleaning
6. **After-Cleaning Recovery** — Triggered on `RESET_DUST`, running spray + wiper and restoring power

---

## Project Structure

<details>
<summary>Click to expand full directory layout</summary>

```text
demo/
├── assets/
│   ├── solarsense-logo.jpg
│   └── solarsense-banner.jpg
├── src/main/java/com/solarsense/
│   ├── SolarSenseApplication.java
│   ├── controller/
│   │   ├── DashboardController.java
│   │   ├── TelemetryController.java
│   │   ├── CleaningController.java
│   │   └── GlobalExceptionHandler.java
│   ├── entity/
│   │   ├── SensorData.java
│   │   └── CleaningRecord.java
│   ├── repository/
│   │   ├── SensorDataRepository.java
│   │   └── CleaningRecordRepository.java
│   ├── service/
│   │   ├── SensorService.java
│   │   └── CleaningDecisionService.java
│   └── dto/
│       └── TelemetryRequest.java
├── src/main/resources/
│   ├── templates/
│   │   ├── dashboard.html
│   │   ├── history.html
│   │   ├── cleaning.html
│   │   └── fragments/navbar.html
│   ├── static/
│   │   ├── css/style.css
│   │   └── js/dashboard.js
│   └── application.properties
├── src/test/java/com/solarsense/
│   ├── controller/
│   │   ├── DashboardAndCleaningControllerTest.java
│   │   └── TelemetryControllerTest.java
│   └── service/
│       ├── CleaningDecisionServiceTest.java
│       └── SensorServiceTest.java
├── wokwi/
│   ├── diagram.json
│   └── main.py
└── pom.xml
```

</details>

---

## Quick Start (Windows)

### 1. Prerequisites
- **Java 21 JDK**
- **MySQL Server 8.x** running on `localhost:3306`
- **ngrok** CLI (for connecting cloud Wokwi ESP32 to `localhost:8080`)

### 2. Database Setup
Create the database (or let `createDatabaseIfNotExist=true` in `application.properties` create it automatically):

```sql
CREATE DATABASE IF NOT EXISTS solarsense_db;
```

Update `src/main/resources/application.properties` if your MySQL credentials differ from `root` / `root`:

```properties
spring.datasource.username=root
spring.datasource.password=root
```

### 3. Run Spring Boot
```powershell
.\mvnw.cmd spring-boot:run
```

Access the web application:
- **Overview Dashboard:** `http://localhost:8080/`
- **Sensor History:** `http://localhost:8080/history`
- **Cleaning & Auto-Control:** `http://localhost:8080/cleaning`

### 4. Connect Wokwi ESP32 via ngrok
1. Keep Spring Boot running on port `8080`.
2. Start ngrok in another terminal:
   ```powershell
   ngrok http 8080
   ```
3. Copy the HTTPS forwarding URL (e.g. `https://xxxx.ngrok-free.app`).
4. Open [wokwi.com](https://wokwi.com/), create an **ESP32 MicroPython** project, paste [`wokwi/diagram.json`](wokwi/diagram.json) and [`wokwi/main.py`](wokwi/main.py), and update `SERVER_URL`:
   ```python
   SERVER_URL = "https://your-ngrok-url.ngrok-free.app"
   ```
5. Start the simulation — watch live charts update every 10 seconds and observe the Water Spray LED (`D26`) and Motor Wiper Servo (`D13`) trigger automatically when dust causes sustained power loss.

---

## Formulas & Decision Rules

### Energy & Financial Loss Calculations
- **Actual Power (W):** `Voltage × Current`
- **Expected Power (W):** `Rated Power × (Irradiance / 1000) × (1 − 0.004 × (Temperature − 25))`
- **Power Loss (W):** `max(0, Expected Power − Actual Power)`
- **Loss Percentage (%):** `(Power Loss / Expected Power) × 100`
- **Energy Loss (kWh):** `(Power Loss × Valid Interval Hours) / 1000` *(gaps > 60s are excluded)*
- **Financial Loss (₹):** `Energy Loss × Electricity Rate`

### Decision Engine Rules
1. **Irradiance `< 200 W/m²`** → `Insufficient sunlight` *(assessment paused)*
2. **Rain detected `= true`** → `Postpone cleaning` *(natural washing active)*
3. **Power loss `< 5%`** → `Normal condition`
4. **Power loss `5% – 10%`** → `Monitor panel`
5. **Persistence gate** → Requires **3 consecutive valid readings** with loss `> 10%`
6. **Sustained loss `> 10%` with low dust (`< 10%`)** → `Inspection required` *(possible shading/wiring fault)*
7. **Sustained loss `> 10%` with elevated dust (`≥ 10%`)** → Compares recoverable energy value against cleaning cost (`₹20`):
   - `10% – 20%` loss → `Cleaning recommended`
   - `> 20%` loss → `High-priority cleaning`

---

## Configuration Reference

| Property | Default | Description |
|---|---|---|
| `solarsense.panel.rated-power` | `100.0` | Rated PV panel capacity (W) |
| `solarsense.electricity.rate` | `8.0` | Tariff rate (₹/kWh) |
| `solarsense.cleaning.cost` | `20.0` | Standard cleaning cost (₹) |
| `solarsense.irradiance.min` | `200.0` | Minimum irradiance threshold (W/m²) |
| `solarsense.device.api-key` | `solarsense-esp32-key-2026` | Shared `X-API-Key` header for ESP32 endpoints |
| `solarsense.device.online-threshold-seconds` | `30` | Window for Online device status |
| `solarsense.telemetry.max-interval-seconds` | `60` | Max gap integrated into energy loss |
| `solarsense.autoclean.enabled` | `true` | Auto-trigger water spray & wiper on sustained dust loss |
| `solarsense.autoclean.cooldown-seconds` | `60` | Minimum cooldown between auto-clean cycles |

---

## API Reference & Sample Requests

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `POST` | `/api/telemetry` | `X-API-Key` | Ingest ESP32 reading & run calculations/decision |
| `GET` | `/api/telemetry/latest` | Public | Latest sensor reading & online flag |
| `GET` | `/api/telemetry/history` | Public | Paginated & date-filtered readings |
| `GET` | `/api/dashboard` | Public | Summary metrics, decision & command status |
| `GET` | `/api/chart-data` | Public | Chronological power series for Chart.js |
| `GET` | `/api/device/command` | `X-API-Key` | Poll pending `RESET_DUST` spray/wiper command |
| `POST` | `/api/device/command/ack` | `X-API-Key` | Acknowledge cleaning command completion |
| `POST` | `/cleaning/complete` | Public | Log manual cleaning & queue dust reset |

<details>
<summary>Sample PowerShell API Requests</summary>

```powershell
# 1. Send Telemetry
$headers = @{
    "Content-Type" = "application/json"
    "X-API-Key"    = "solarsense-esp32-key-2026"
}
$body = '{
  "deviceId": "ESP32_SOLAR_001",
  "voltage": 21.5,
  "current": 3.2,
  "temperature": 42.5,
  "irradiance": 850,
  "dustPercentage": 15.5,
  "rainDetected": false
}'
Invoke-RestMethod -Uri "http://localhost:8080/api/telemetry" -Method Post -Headers $headers -Body $body

# 2. Poll Device Command
Invoke-RestMethod -Uri "http://localhost:8080/api/device/command?deviceId=ESP32_SOLAR_001" -Method Get -Headers @{ "X-API-Key" = "solarsense-esp32-key-2026" }

# 3. Acknowledge Device Command
Invoke-RestMethod -Uri "http://localhost:8080/api/device/command/ack" -Method Post -Headers $headers -Body '{"deviceId":"ESP32_SOLAR_001","command":"RESET_DUST"}'

# 4. Record Cleaning Completion
Invoke-RestMethod -Uri "http://localhost:8080/cleaning/complete" -Method Post -Headers @{ "Content-Type" = "application/json" } -Body '{"cleaningCost":20.0,"notes":"Manual panel wash"}'
```

</details>

---

## Running Tests

```powershell
.\mvnw.cmd test
```
