<div align="center">
☀️ SolarSense
CONDITION-DRIVEN SOLAR ENERGY INTELLIGENCE
Monitor smarter · Reduce energy loss · Clean when it matters
![Java](https://img.shields.io/badge/Java-21-38BDF8?style=for-the-badge&logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.x-35E5B3?style=for-the-badge&logo=springboot)
![MySQL](https://img.shields.io/badge/MySQL-8.x-38BDF8?style=for-the-badge&logo=mysql)
![ESP32](https://img.shields.io/badge/ESP32-MicroPython-FBBF24?style=for-the-badge&logo=espressif)
![Status](https://img.shields.io/badge/Status-MVP-35E5B3?style=for-the-badge)
Overview · Architecture · Quick start · API · Decision engine
</div>
---
⚡ Overview
SolarSense is a lightweight IoT-enabled solar photovoltaic monitoring and cleaning management system designed for a 100 W PV panel. It monitors environmental conditions, estimates energy and financial losses, and determines when cleaning is appropriate.
> [!NOTE]
> SolarSense uses a deterministic, configurable rule-based intelligent decision engine (`CleaningDecisionService`), not a trained machine learning model or external AI API.
✨ Core capabilities
Module	Capability
⚡ Live telemetry	Voltage, current, temperature and solar irradiance
📉 Loss analytics	Actual versus expected power, energy and financial losses
🧠 Decision engine	Sustained loss detection, dust assessment and economic evaluation
💧 Cleaning automation	Simulated water spray, servo wiper and dust reset
📊 Dashboard	Thymeleaf interface with Chart.js analytics
🗃️ History	Persistent telemetry and cleaning records
📡 Connectivity	ESP32 telemetry, command polling and acknowledgements
🏗️ Architecture
```mermaid
flowchart LR
    A[ESP32 / Wokwi] -->|HTTPS telemetry| B[Spring Boot REST API]
    B --> C[SensorService]
    C --> D[(MySQL)]
    C --> E[CleaningDecisionService]
    E --> F[Cleaning command]
    F -->|Device polling| A
    A -->|Completion acknowledgement| B
    D --> G[Thymeleaf dashboard]
    E --> G
    G -->|Manual cleaning| B
```
🛠️ Technology stack
Layer	Technology
Backend	Java 21, Spring Boot 3.x, Spring MVC, Spring Data JPA, Bean Validation, Lombok
Frontend	Thymeleaf, HTML, CSS, Vanilla JavaScript, Chart.js
Database	MySQL 8.x — `solarsense_db`
IoT	ESP32, MicroPython, Wokwi
Build	Maven Wrapper
Connectivity	ngrok HTTPS tunnel
📂 Project structure
```text
demo/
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
│   └── dto/TelemetryRequest.java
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
├── src/test/java/com/solarsense/service/
│   ├── SensorServiceTest.java
│   └── CleaningDecisionServiceTest.java
├── wokwi/
│   ├── main.py
│   └── diagram.json
└── pom.xml
```
🚀 Quick start
01 — Prerequisites
Install Java 21, MySQL 8.x and ngrok. Ensure MySQL is running on port 3306.
02 — Database configuration
```sql
CREATE DATABASE IF NOT EXISTS solarsense_db;
```
Alternatively, use the existing `createDatabaseIfNotExist=true` JDBC option. Update `src/main/resources/application.properties` with your local database credentials.
```properties
spring.datasource.username=root
spring.datasource.password=root
```
The credentials above are local development examples only.
03 — Launch the application
From the project root in Windows PowerShell:
```powershell
.\mvnw.cmd spring-boot:run
```
Page	URL
Overview	http://localhost:8080/
Sensor history	http://localhost:8080/history
Cleaning management	http://localhost:8080/cleaning
04 — Connect the ESP32 simulator
Start a second terminal:
```powershell
ngrok http 8080
```
Create an ESP32 MicroPython project at Wokwi. Copy `wokwi/main.py` and `wokwi/diagram.json` into the simulator and update the server URL:
```python
SERVER_URL = "https://your-ngrok-url.ngrok-free.app"
```
Start the simulation. Telemetry is submitted every 10 seconds and the device polls for `RESET_DUST` commands. Cloud-hosted Wokwi cannot directly access your computer's localhost.
> [!WARNING]
> Before exposing the application publicly, protect operator pages and cleaning endpoints, replace default credentials and use a strong device API key. An ngrok tunnel alone does not provide application authorization.
🔌 IoT hardware simulation
Component	ESP32 connection	Purpose
Blue LED	GPIO 26 through 220 Ω resistor	Simulated water pump
Servo motor	GPIO 13, PWM 50 Hz	Panel wiper
```mermaid
flowchart TD
    A[Cleaning command received] --> B[Activate simulated water spray]
    B --> C[Perform three wiper sweeps]
    C --> D[Final dry wipe]
    D --> E[Reset simulated dust]
    E --> F[Acknowledge completion]
    F --> G[Resume telemetry]
```
This is a simulation, not a validated physical pump or motor control circuit.
🧠 Decision engine
Rules are evaluated using valid telemetry and configurable thresholds.
Condition	Recommendation
Irradiance below 200 W/m²	Insufficient sunlight — pause evaluation
Rain detected	Postpone cleaning
Loss below 5%	Normal condition
Loss 5–10%	Monitor panel
Loss above 10%, fewer than 3 consecutive valid readings	Continue monitoring
Sustained loss above 10%, dust below 10%	Inspection required
Sustained loss above 10% up to 20%, dust at least 10%	Recommend cleaning if economically justified
Sustained loss above 20%, dust at least 10%	High-priority cleaning if economically justified
Automatic cleaning is configurable and subject to cooldown. Estimated recoverable energy value is compared with cleaning cost. The forecast period should be verified in the existing service implementation.
📐 Energy loss model
```text
Actual power (W)    = Voltage × Current
Expected power (W)  = Rated power × (Irradiance / 1000)
                      × (1 − 0.004 × (Temperature − 25))
Power loss (W)      = max(0, Expected power − Actual power)
Loss percentage     = (Power loss / Expected power) × 100
Energy loss (kWh)   = Power loss × Interval (hours) / 1000
Financial loss (₹)  = Energy loss × Electricity tariff
```
The expected-power formula is a simplified model, not a calibrated PV performance guarantee. Percentage loss requires positive expected power. Telemetry gaps exceeding the configured maximum are excluded from energy integration.
Economic example: A 100 W panel with 20% recoverable loss and five equivalent peak sunlight hours per day loses approximately 0.1 kWh/day, worth ₹0.80 at ₹8/kWh. A ₹20 cleaning would take approximately 25 days to break even, assuming complete recovery and constant conditions.
⚙️ Configuration
All properties below belong in `application.properties`.
Property	Default	Purpose
`solarsense.panel.rated-power`	100.0	Rated panel watts
`solarsense.electricity.rate`	8.0	Tariff in ₹/kWh
`solarsense.cleaning.cost`	20.0	Cleaning cost in ₹
`solarsense.irradiance.min`	200.0	Minimum evaluation irradiance
`solarsense.device.api-key`	`solarsense-esp32-key-2026`	Development device key; replace before deployment
`solarsense.device.online-threshold-seconds`	30	Device online window
`solarsense.telemetry.max-interval-seconds`	60	Maximum integrated telemetry gap
`solarsense.autoclean.enabled`	true	Enable automatic cleaning
`solarsense.autoclean.cooldown-seconds`	60	Simulation cooldown
📡 API reference
Base URL: `http://localhost:8080`
Method	Endpoint	Purpose
POST	`/api/telemetry`	Submit sensor readings
GET	`/api/telemetry/latest`	Latest reading
GET	`/api/dashboard`	Dashboard summary
GET	`/api/device/command?deviceId=ESP32_SOLAR_001`	Poll device command
POST	`/api/device/command/ack`	Acknowledge command
POST	`/cleaning/complete`	Record manual cleaning completion
Submit telemetry — PowerShell
```powershell
$base = "http://localhost:8080"
$headers = @{ "X-API-Key" = "solarsense-esp32-key-2026" }
$body = @{
    deviceId = "ESP32_SOLAR_001"
    voltage = 21.5
    current = 3.2
    temperature = 42.5
    irradiance = 850
    dustPercentage = 15.5
    rainDetected = $false
} | ConvertTo-Json
Invoke-RestMethod -Uri "$base/api/telemetry" -Method Post -Headers $headers -ContentType "application/json" -Body $body
```
Read dashboard and latest telemetry
```powershell
Invoke-RestMethod -Uri "$base/api/dashboard"
Invoke-RestMethod -Uri "$base/api/telemetry/latest"
```
Poll and acknowledge commands
```powershell
Invoke-RestMethod -Uri "$base/api/device/command?deviceId=ESP32_SOLAR_001" -Headers $headers
$ack = '{"deviceId":"ESP32_SOLAR_001","command":"RESET_DUST"}'
Invoke-RestMethod -Uri "$base/api/device/command/ack" -Method Post -Headers $headers -ContentType "application/json" -Body $ack
```
Record manual cleaning completion
```powershell
$cleaning = '{"cleaningCost":20.0,"notes":"Manual panel wash"}'
Invoke-RestMethod -Uri "$base/cleaning/complete" -Method Post -ContentType "application/json" -Body $cleaning
```
🧪 Testing
```powershell
.\mvnw.cmd test
```
Existing test classes: `SensorServiceTest` and `CleaningDecisionServiceTest`.
🔮 Future roadmap
The following are proposed enhancements, not implemented features:
[ ] Futuristic dark dashboard with Lucide icons and custom SVG branding
[ ] Animated solar panel digital twin
[ ] Live cleaning progress and unique command identifiers
[ ] Advanced energy recovery forecasts and ROI analytics
[ ] Server-Sent Events and CSV exports
[ ] Operator authentication and hardened device security
[ ] Physical hardware validation and actuator safety controls
---
<div align="center">
☀️ SolarSense
Condition-driven cleaning. Data-driven energy management.
Built with Java · Spring Boot · MySQL · ESP32
</div>
