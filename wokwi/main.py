import network
import time
import ujson
import urandom
import urequests
from machine import Pin, PWM

# ============================================================
# SolarSense AI - Wokwi ESP32 MicroPython Telemetry & Auto-Clean Simulator
# ============================================================
# Replace SERVER_URL with your active ngrok HTTPS URL before running in Wokwi.
SERVER_URL = "https://your-ngrok-url.ngrok-free.app"
API_KEY = "solarsense-esp32-key-2026"
DEVICE_ID = "ESP32_SOLAR_001"

WIFI_SSID = "Wokwi-GUEST"
WIFI_PASSWORD = ""

RATED_POWER_W = 100.0
TELEMETRY_INTERVAL_SEC = 10
MAX_HTTP_RETRIES = 3

# Hardware pins
status_led = Pin(2, Pin.OUT)
water_spray_pin = Pin(26, Pin.OUT)
wiper_servo = PWM(Pin(13), freq=50)

WATER_SPRAY_SOAK_SEC = 1.5
WIPER_MIN_ANGLE = 15
WIPER_MAX_ANGLE = 165
WIPER_SWEEPS_WITH_SPRAY = 3


def set_wiper_angle(angle):
    angle = max(0, min(180, angle))
    # Map 0..180 deg to 0.5ms..2.5ms pulse on 20ms (50Hz) period using 16-bit duty
    duty_u16 = int(1638 + (angle / 180.0) * (8192 - 1638))
    wiper_servo.duty_u16(duty_u16)


def sweep_wiper(step_delay=0.02):
    for angle in range(WIPER_MIN_ANGLE, WIPER_MAX_ANGLE + 1, 10):
        set_wiper_angle(angle)
        time.sleep(step_delay)
    for angle in range(WIPER_MAX_ANGLE, WIPER_MIN_ANGLE - 1, -10):
        set_wiper_angle(angle)
        time.sleep(step_delay)


def run_water_spray_and_wiper():
    print("[Auto-Clean] Starting water spray (GPIO 26)...")
    water_spray_pin.value(1)
    time.sleep(WATER_SPRAY_SOAK_SEC)

    print("[Auto-Clean] Running motor wiper (GPIO 13) with water spray...")
    for cycle in range(1, WIPER_SWEEPS_WITH_SPRAY + 1):
        print("[Auto-Clean] Wiper sweep", cycle, "of", WIPER_SWEEPS_WITH_SPRAY)
        sweep_wiper()

    print("[Auto-Clean] Stopping water spray; performing final dry wipe...")
    water_spray_pin.value(0)
    sweep_wiper()
    set_wiper_angle(WIPER_MIN_ANGLE)
    print("[Auto-Clean] Cleaning cycle complete.")


def rand_range(low, high):
    return low + (urandom.getrandbits(16) / 65535.0) * (high - low)


def clamp(val, low, high):
    return max(low, min(high, val))


def connect_wifi():
    wlan = network.WLAN(network.STA_IF)
    wlan.active(True)
    if wlan.isconnected():
        return True

    print("Connecting to Wi-Fi:", WIFI_SSID)
    wlan.connect(WIFI_SSID, WIFI_PASSWORD)
    attempts = 0
    while not wlan.isconnected() and attempts < 30:
        time.sleep(0.5)
        attempts += 1

    if wlan.isconnected():
        print("Wi-Fi connected. IP:", wlan.ifconfig()[0])
        return True

    print("Wi-Fi connection failed.")
    return False


def build_headers():
    return {
        "Content-Type": "application/json",
        "X-API-Key": API_KEY,
        "ngrok-skip-browser-warning": "true",
    }


def post_telemetry(payload):
    url = SERVER_URL.rstrip("/") + "/api/telemetry"
    body = ujson.dumps(payload)

    for attempt in range(1, MAX_HTTP_RETRIES + 1):
        resp = None
        try:
            resp = urequests.post(url, data=body, headers=build_headers())
            status = resp.status_code
            text = resp.text
            if 200 <= status < 300:
                print("[Telemetry OK]", status, text)
                return True
            print("[Telemetry HTTP Error]", status, text)
        except Exception as exc:
            print("[Telemetry Error] Attempt", attempt, "failed:", exc)
        finally:
            if resp is not None:
                resp.close()

        if attempt < MAX_HTTP_RETRIES:
            time.sleep(2)

    return False


def check_and_execute_cleaning_command():
    cmd_url = SERVER_URL.rstrip("/") + "/api/device/command?deviceId=" + DEVICE_ID
    ack_url = SERVER_URL.rstrip("/") + "/api/device/command/ack"

    resp = None
    command_pending = False
    clean_mode = "MANUAL"
    try:
        resp = urequests.get(cmd_url, headers=build_headers())
        if resp.status_code == 200:
            data = ujson.loads(resp.text)
            if data.get("pending") and data.get("command") == "RESET_DUST":
                command_pending = True
                clean_mode = data.get("mode", "MANUAL")
    except Exception as exc:
        print("[Command Check Error]", exc)
    finally:
        if resp is not None:
            resp.close()

    if not command_pending:
        return False

    print("[Command Received] RESET_DUST (", clean_mode, ") -> Activating water spray & motor wiper.")
    run_water_spray_and_wiper()

    ack_resp = None
    try:
        ack_body = ujson.dumps({
            "deviceId": DEVICE_ID,
            "command": "RESET_DUST",
            "mode": clean_mode,
        })
        ack_resp = urequests.post(ack_url, data=ack_body, headers=build_headers())
        print("[Command Ack]", ack_resp.status_code, ack_resp.text)
    except Exception as exc:
        print("[Command Ack Error]", exc)
    finally:
        if ack_resp is not None:
            ack_resp.close()

    return True


class SolarPanelSimulator:
    def __init__(self):
        self.scenario = "normal"
        self.step_in_scenario = 0
        self.dust = 1.5

    def reset_after_cleaning(self):
        self.dust = 0.8
        self.scenario = "after_cleaning"
        self.step_in_scenario = 0

    def next_reading(self):
        self.step_in_scenario += 1

        if self.scenario == "normal":
            voltage = rand_range(21.0, 22.4)
            temperature = rand_range(28.0, 34.0)
            irradiance = rand_range(840.0, 920.0)
            rain_detected = False
            self.dust = clamp(self.dust + rand_range(0.4, 0.8), 0.0, 40.0)
            if self.step_in_scenario >= 3:
                self.scenario = "dust_accumulation"
                self.step_in_scenario = 0

        elif self.scenario == "dust_accumulation":
            voltage = rand_range(19.5, 21.5)
            temperature = rand_range(33.0, 41.0)
            irradiance = rand_range(830.0, 910.0)
            rain_detected = False
            self.dust = clamp(self.dust + rand_range(2.2, 3.5), 0.0, 40.0)
            if self.dust >= 35.0 or self.step_in_scenario >= 12:
                self.scenario = "high_temperature"
                self.step_in_scenario = 0

        elif self.scenario == "high_temperature":
            voltage = rand_range(18.2, 19.8)
            temperature = rand_range(52.0, 59.0)
            irradiance = rand_range(860.0, 940.0)
            rain_detected = False
            if self.step_in_scenario >= 3:
                self.scenario = "low_sunlight"
                self.step_in_scenario = 0

        elif self.scenario == "low_sunlight":
            voltage = rand_range(18.0, 19.2)
            temperature = rand_range(25.0, 30.0)
            irradiance = rand_range(95.0, 175.0)
            rain_detected = False
            if self.step_in_scenario >= 3:
                self.scenario = "rainfall"
                self.step_in_scenario = 0

        elif self.scenario == "rainfall":
            voltage = rand_range(18.6, 20.2)
            temperature = rand_range(25.0, 28.0)
            irradiance = rand_range(380.0, 520.0)
            rain_detected = True
            self.dust = clamp(self.dust - rand_range(2.0, 4.0), 0.0, 40.0)
            if self.step_in_scenario >= 3:
                self.scenario = "normal"
                self.step_in_scenario = 0

        else:  # after_cleaning
            voltage = rand_range(21.4, 22.8)
            temperature = rand_range(28.0, 33.0)
            irradiance = rand_range(850.0, 930.0)
            rain_detected = False
            self.dust = clamp(self.dust + rand_range(0.1, 0.3), 0.0, 40.0)
            if self.step_in_scenario >= 3:
                self.scenario = "normal"
                self.step_in_scenario = 0

        temp_factor = 1.0 - 0.004 * (temperature - 25.0)
        expected_power = max(0.0, RATED_POWER_W * (irradiance / 1000.0) * temp_factor)

        dust_loss_fraction = clamp((self.dust / 100.0) + rand_range(-0.005, 0.01), 0.0, 0.85)
        if rain_detected:
            dust_loss_fraction = clamp(dust_loss_fraction + 0.05, 0.0, 0.85)

        actual_power = max(0.0, expected_power * (1.0 - dust_loss_fraction))
        current = actual_power / voltage if voltage > 0 else 0.0

        return {
            "deviceId": DEVICE_ID,
            "voltage": round(voltage, 2),
            "current": round(current, 2),
            "temperature": round(temperature, 1),
            "irradiance": round(irradiance, 1),
            "dustPercentage": round(self.dust, 1),
            "rainDetected": rain_detected,
        }


def main():
    water_spray_pin.value(0)
    set_wiper_angle(WIPER_MIN_ANGLE)
    connect_wifi()
    sim = SolarPanelSimulator()

    while True:
        if not connect_wifi():
            time.sleep(5)
            continue

        status_led.value(1)
        reading = sim.next_reading()
        print("Scenario:", sim.scenario, "| Payload:", reading)
        post_telemetry(reading)

        if check_and_execute_cleaning_command():
            sim.reset_after_cleaning()

        status_led.value(0)
        time.sleep(TELEMETRY_INTERVAL_SEC)


main()
