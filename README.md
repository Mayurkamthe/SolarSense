<div align="center">

<img src="assets/solarsense-logo.jpg" alt="SolarSense Logo" width="132" />

# SolarSense

**Condition-Driven Solar Energy Intelligence**

*Monitor smarter · Reduce energy loss · Clean when it matters*

<p>
  <img src="https://img.shields.io/badge/Java-21-1f2933?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring_Boot-3.4.4-2e6f40?style=for-the-badge&logo=springboot&logoColor=white" alt="Spring Boot 3.4.4" />
  <img src="https://img.shields.io/badge/MySQL-8.x-1f2933?style=for-the-badge&logo=mysql&logoColor=white" alt="MySQL 8.x" />
  <img src="https://img.shields.io/badge/Thymeleaf-MVC-2e6f40?style=for-the-badge&logo=thymeleaf&logoColor=white" alt="Thymeleaf" />
  <img src="https://img.shields.io/badge/Chart.js-4.4-1f2933?style=for-the-badge&logo=chartdotjs&logoColor=white" alt="Chart.js" />
  <img src="https://img.shields.io/badge/ESP32-MicroPython-2e6f40?style=for-the-badge&logo=espressif&logoColor=white" alt="ESP32 MicroPython" />
  <img src="https://img.shields.io/badge/Status-MVP-2e6f40?style=for-the-badge" alt="Status MVP" />
</p>

<p>
  <a href="#overview">Overview</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#quick-start">Quick Start</a> ·
  <a href="#docker--render-deployment">Docker &amp; Render</a> ·
  <a href="#iot-hardware-simulation">Hardware Sim</a> ·
  <a href="#decision-engine">Decision Engine</a> ·
  <a href="#api-reference">API</a> ·
  <a href="#future-roadmap">Roadmap</a>
</p>

<br />

<img src="assets/solarsense-banner.jpg" alt="SolarSense System Architecture Banner" width="880" />

</div>

---

## Overview

**SolarSense** is a lightweight IoT-enabled solar photovoltaic monitoring and cleaning management system designed for a **100 W** PV panel. It monitors environmental conditions, estimates power, energy, and financial losses, and determines when automated or manual cleaning is economically justified.

> [!NOTE]
> SolarSense uses a deterministic, configurable **rule-based intelligent decision engine** (`CleaningDecisionService`), not a trained machine learning model or external AI API.

### Core Capabilities

| Module | Capability |
|---|---|
| **Live Telemetry** | Voltage, current, panel temperature, solar irradiance, dust level, and rain state |
| **Loss Analytics** | Actual vs. expected power, interval-bounded energy loss (kWh), and financial loss (₹) |
| **Decision Engine** | Sustained loss detection, dust assessment, low-dust inspection alerts, and economic ROI check |
| **Cleaning Automation** | Automated & manual water spray (`GPIO 26`) + servo motor wiper (`GPIO 13`) with dust reset |
| **Responsive Dashboard** | Thymeleaf + Chart.js web app with 10s live refresh and desktop/mobile layouts |
| **History & Audit** | Persistent MySQL telemetry history (date-filtered & paginated) and cleaning records |
| **Device Connectivity** | ESP32 telemetry ingestion, 30s online/offline tracking, command polling, and acknowledgments |

---

## Architecture

```mermaid
flowchart LR
    A["ESP32 / Wokwi"] -->|"HTTPS Telemetry (X-API-Key)"| B["Spring Boot REST API"]
    B --> C["SensorService"]
    C --> D[("MySQL: solarsense_db")]
    C --> E["CleaningDecisionService"]
    E -->|"Auto-Clean Trigger"| F["Cleaning Command Queue"]
    F -->|"Device Polling"| A
    A -->|"Completion Ack"| B
    D --> G["Thymeleaf + Chart.js UI"]
    E --> G
    G -->|"Manual Cleaning"| B
```

### Technology Stack

| Layer | Technology |
|---|---|
| **Backend** | Java 21, Spring Boot 3.4.4, Spring MVC, Spring Data JPA, Bean Validation, Lombok |
| **Frontend** | Thymeleaf, Semantic HTML5, Plain CSS (PC + Mobile responsive), Vanilla JavaScript, Chart.js 4.4 |
| **Database** | MySQL 8.x — `solarsense_db` (`sensor_data`, `cleaning_record`) |
| **IoT Simulation** | ESP32 DevKit v1, MicroPython, Wokwi |
| **Build & Test** | Maven Wrapper (`mvnw.cmd`), JUnit 5, Mockito, Spring MockMvc |
| **Connectivity** | ngrok HTTPS tunnel |

### Project Structure

<details>
<summary>Click to expand project directory tree</summary>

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
│       ├── SensorServiceTest.java
│       └── CleaningDecisionServiceTest.java
├── wokwi/
│   ├── main.py
│   └── diagram.json
└── pom.xml
```

</details>

---

## Quick Start

### 01 — Prerequisites
Install **Java 21**, **MySQL 8.x**, and **ngrok**. Ensure MySQL is running on port `3306`.

### 02 — Database Configuration
```sql
CREATE DATABASE IF NOT EXISTS solarsense_db;
```
Alternatively, rely on the `createDatabaseIfNotExist=true` JDBC option already configured in `src/main/resources/application.properties`, and update your local MySQL credentials if needed:

```properties
spring.datasource.username=root
spring.datasource.password=root
```
*(The credentials above are local development defaults only.)*

### 03 — Launch the Application
From the project root (`d:\firstapp\BEELE\demo`) in Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

| Page | URL |
|---|---|
| **Overview Dashboard** | `http://localhost:8080/` |
| **Sensor History** | `http://localhost:8080/history` |
| **Cleaning Management** | `http://localhost:8080/cleaning` |

### 04 — Connect the ESP32 Simulator
1. Start a second terminal and expose port `8080`:
   ```powershell
   ngrok http 8080
   ```
2. Open [wokwi.com](https://wokwi.com/) and create an **ESP32 MicroPython** project.
3. Copy [`wokwi/main.py`](wokwi/main.py) and [`wokwi/diagram.json`](wokwi/diagram.json) into the simulator and update the server URL:
   ```python
   SERVER_URL = "https://your-ngrok-url.ngrok-free.app"
   ```
4. Start the simulation. Telemetry is submitted every 10 seconds and the device polls for `RESET_DUST` commands. Cloud-hosted Wokwi cannot directly access `localhost`.

> [!WARNING]
> Before exposing the application publicly, protect operator pages and cleaning endpoints, replace default credentials, and use a strong device API key. An ngrok tunnel alone does not provide application authorization.

---

## Docker & Render Deployment

SolarSense includes a multi-stage [`Dockerfile`](Dockerfile), [`docker-compose.yml`](docker-compose.yml), and [`render.yaml`](render.yaml) Blueprint for cloud hosting on **Render**.

### Option A — Deploy to Render (Docker)
1. Provision a hosted MySQL 8 database (for example on Aiven, Railway, or Clever Cloud — Render managed DBs are PostgreSQL-only).
2. In the [Render Dashboard](https://dashboard.render.com/), choose **New → Blueprint** (or **New → Web Service** with **Docker** runtime) and connect `Mayurkamthe/SolarSense`.
3. Set the required environment variables:
   - `SPRING_DATASOURCE_URL` (JDBC MySQL URL, e.g. `jdbc:mysql://<host>:<port>/solarsense_db?useSSL=true&serverTimezone=Asia/Kolkata`)
   - `SPRING_DATASOURCE_USERNAME`
   - `SPRING_DATASOURCE_PASSWORD`
   - `SOLARSENSE_API_KEY` (matching `API_KEY` in `wokwi/main.py`)
4. Once deployed, update `SERVER_URL` in [`wokwi/main.py`](wokwi/main.py) to your Render HTTPS URL (`https://<your-service>.onrender.com`) — **no ngrok tunnel needed**.

### Option B — Local Docker Compose
```powershell
docker compose up --build
```
This builds the Spring Boot container and starts MySQL 8.0 locally at `http://localhost:8080/`.

---

## IoT Hardware Simulation

| Component | ESP32 Connection | Purpose |
|---|---|---|
| **Onboard Status LED** | `GPIO 2` | Telemetry transmission & polling indicator |
| **Blue LED + 220 Ω Resistor** | `GPIO 26` (`D26`) | Simulated water spray pump |
| **Servo Motor (PWM 50 Hz)** | `GPIO 13` (`D13`) | Panel wiper (`15° ↔ 165°`) |

```mermaid
flowchart TD
    A["Cleaning command received (RESET_DUST)"] --> B["Activate simulated water spray (GPIO 26)"]
    B --> C["Perform three wiper sweeps (GPIO 13)"]
    C --> D["Stop spray & run final dry wipe"]
    D --> E["Reset simulated dust to 0.8%"]
    E --> F["Acknowledge completion (/api/device/command/ack)"]
    F --> G["Resume telemetry (After-cleaning state)"]
```

*(This is a Wokwi simulation, not a validated physical pump or motor control circuit.)*

---

## Decision Engine

Rules are evaluated using valid telemetry (`irradiance >= 200 W/m²` and `rainDetected == false`) and configurable thresholds:

| Condition | Recommendation |
|---|---|
| Irradiance below `200 W/m²` | **Insufficient sunlight** — pause evaluation |
| Rain detected | **Postpone cleaning** |
| Loss below `5%` | **Normal condition** |
| Loss `5% – 10%` | **Monitor panel** |
| Loss above `10%`, fewer than 3 consecutive valid readings | **Continue monitoring** |
| Sustained loss above `10%`, dust below `10%` | **Inspection required** |
| Sustained loss `10% – 20%`, dust at least `10%` | **Cleaning recommended** *(if recovery ≥ ₹20 cost)* |
| Sustained loss above `20%`, dust at least `10%` | **High-priority cleaning** *(if recovery ≥ ₹20 cost)* |

Automatic cleaning (`solarsense.autoclean.enabled=true`) triggers water spray + motor wiper automatically when cleaning is recommended and is subject to the configured cooldown (`60s`).

---

## Energy Loss Model

```text
Actual power (W)    = Voltage × Current
Expected power (W)  = Rated power × (Irradiance / 1000)
                      × (1 − 0.004 × (Temperature − 25))
Power loss (W)      = max(0, Expected power − Actual power)
Loss percentage     = (Power loss / Expected power) × 100
Energy loss (kWh)   = Power loss × Interval (hours) / 1000
Financial loss (₹)  = Energy loss × Electricity tariff
```

- The expected-power formula is a simplified model, not a calibrated PV performance guarantee.
- Percentage loss is guarded against zero/negative expected power.
- Telemetry gaps exceeding `solarsense.telemetry.max-interval-seconds` (`60s`) are excluded from energy integration.
- **Economic example:** A `100 W` panel with `20%` recoverable loss (`20 W`) and `5` equivalent peak sunlight hours/day loses `0.10 kWh/day` (`₹0.80/day` at `₹8/kWh`). Over the configured `250`-hour recovery horizon (`~50` days of peak sun), recoverable energy equals `5.0 kWh` (`₹40.00`), exceeding the `₹20.00` cleaning cost.

---

## Configuration

All properties below are defined in [`src/main/resources/application.properties`](src/main/resources/application.properties):

| Property | Default | Purpose |
|---|---|---|
| `solarsense.panel.rated-power` | `100.0` | Rated panel watts |
| `solarsense.electricity.rate` | `8.0` | Tariff in ₹/kWh |
| `solarsense.cleaning.cost` | `20.0` | Cleaning cost in ₹ |
| `solarsense.irradiance.min` | `200.0` | Minimum evaluation irradiance (W/m²) |
| `solarsense.device.api-key` | `solarsense-esp32-key-2026` | Development device key; replace before deployment |
| `solarsense.device.online-threshold-seconds` | `30` | Device online window |
| `solarsense.telemetry.max-interval-seconds` | `60` | Maximum integrated telemetry gap |
| `solarsense.autoclean.enabled` | `true` | Enable automatic water spray & wiper |
| `solarsense.autoclean.cooldown-seconds` | `60` | Cooldown between auto-cleaning triggers |

---

## API Reference

Base URL: `http://localhost:8080`

| Method | Endpoint | Auth | Purpose |
|---|---|---|---|
| `POST` | `/api/telemetry` | `X-API-Key` | Submit sensor readings |
| `GET` | `/api/telemetry/latest` | Public | Latest reading & online status |
| `GET` | `/api/telemetry/history` | Public | Paginated & date-filtered readings |
| `GET` | `/api/dashboard` | Public | Dashboard summary & decision state |
| `GET` | `/api/chart-data` | Public | Chronological chart series |
| `GET` | `/api/device/command?deviceId=ESP32_SOLAR_001` | `X-API-Key` | Poll device command |
| `POST` | `/api/device/command/ack` | `X-API-Key` | Acknowledge command completion |
| `POST` | `/cleaning/complete` | Public | Record manual cleaning completion |

<details>
<summary>Sample PowerShell API Requests</summary>

```powershell
$base = "http://localhost:8080"
$headers = @{ "X-API-Key" = "solarsense-esp32-key-2026" }

# 1. Submit telemetry
$body = @{
    deviceId       = "ESP32_SOLAR_001"
    voltage        = 21.5
    current        = 3.2
    temperature    = 42.5
    irradiance     = 850
    dustPercentage = 15.5
    rainDetected   = $false
} | ConvertTo-Json
Invoke-RestMethod -Uri "$base/api/telemetry" -Method Post -Headers $headers -ContentType "application/json" -Body $body

# 2. Read dashboard and latest telemetry
Invoke-RestMethod -Uri "$base/api/dashboard"
Invoke-RestMethod -Uri "$base/api/telemetry/latest"

# 3. Poll and acknowledge commands
Invoke-RestMethod -Uri "$base/api/device/command?deviceId=ESP32_SOLAR_001" -Headers $headers
$ack = '{"deviceId":"ESP32_SOLAR_001","command":"RESET_DUST"}'
Invoke-RestMethod -Uri "$base/api/device/command/ack" -Method Post -Headers $headers -ContentType "application/json" -Body $ack

# 4. Record manual cleaning completion
$cleaning = '{"cleaningCost":20.0,"notes":"Manual panel wash"}'
Invoke-RestMethod -Uri "$base/cleaning/complete" -Method Post -ContentType "application/json" -Body $cleaning
```

</details>

---

## Testing

```powershell
.\mvnw.cmd test
```

Test suites:
- `SensorServiceTest` — power/energy/financial loss math, telemetry gap exclusion, online/offline detection, auto-cleaning trigger
- `CleaningDecisionServiceTest` — irradiance, rain, loss thresholds, 3-reading persistence, inspection, ROI check
- `TelemetryControllerTest` — `X-API-Key` auth, validation, command polling
- `DashboardAndCleaningControllerTest` — Thymeleaf view rendering, cleaning completion, auto-clean toggle

---

## Future Roadmap

Proposed enhancements (not yet implemented):

- [ ] Animated solar panel digital twin
- [ ] Live cleaning progress bar and unique command IDs
- [ ] Server-Sent Events (SSE) and CSV history exports
- [ ] Operator authentication and hardened device security
- [ ] Physical pump relay and limit-switch safety validation

---

<div align="center">

<img src="assets/solarsense-logo.jpg" alt="SolarSense" width="42" />

**SolarSense** — Condition-driven cleaning. Data-driven energy management.

*Built with Java 21 · Spring Boot · MySQL · Thymeleaf · Chart.js · ESP32 MicroPython*

</div>
