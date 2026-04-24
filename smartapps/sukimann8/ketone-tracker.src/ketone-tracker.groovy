/**
 *  Copyright 2024 sukimann8
 *
 *  Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License. You may obtain a copy of the License at:
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software distributed under the License is distributed
 *  on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License
 *  for the specific language governing permissions and limitations under the License.
 *
 *  Ketone Tracker
 *
 *  Author: sukimann8
 *  Date: 2024-01-01
 *
 *  Tracks blood/urine ketone levels by analyzing a photo of a ketone test strip.
 *  Send the image URL to the app's HTTP endpoint (/analyze) and it will:
 *    1. Call Google Cloud Vision API to detect the dominant color of the strip
 *    2. Map that color to a mmol/L reading
 *    3. Update the linked Ketone Sensor virtual device
 *    4. Send a push/SMS notification if ketones are elevated
 *
 *  Setup:
 *    - Install this SmartApp and create/select a "Ketone Sensor" virtual device
 *    - Enter your Google Cloud Vision API key in preferences
 *    - POST to <app-endpoint>/analyze with JSON body: { "imageUrl": "<url>" }
 *      or include an "imageBase64" field with a base64-encoded JPEG/PNG
 */

definition(
    name:        "Ketone Tracker",
    namespace:   "sukimann8",
    author:      "sukimann8",
    description: "Analyzes photos of ketone test strips and logs readings to a virtual sensor.",
    category:    "Health & Wellness",
    iconUrl:     "https://s3.amazonaws.com/smartapp-icons/HealthAndWellness/App-SleepyTime.png",
    iconX2Url:   "https://s3.amazonaws.com/smartapp-icons/HealthAndWellness/App-SleepyTime@2x.png",
    oauth:       [displayName: "Ketone Tracker", displayLink: ""]
)

preferences {
    page(name: "mainPage", title: "Ketone Tracker Setup", install: true, uninstall: true) {
        section("Virtual Ketone Sensor") {
            input "ketoneSensor", "device.ketoneSensor", title: "Select your Ketone Sensor device",
                  required: true, multiple: false
        }
        section("Google Cloud Vision API") {
            input "visionApiKey", "password", title: "API Key", required: true
        }
        section("Notifications") {
            input "notifyOnElevated", "bool", title: "Notify when ketones are elevated (≥ small)?",
                  defaultValue: true
            input "notifyOnHigh", "bool", title: "Notify when ketones are high (≥ moderate)?",
                  defaultValue: true
            input("recipients", "contact", title: "Send notifications to", required: false) {
                input "phone", "phone", title: "Phone number (SMS)", required: false
            }
        }
        section("Daily Reminder") {
            input "reminderTime", "time", title: "Remind me to test at (optional)", required: false
        }
    }
}

// ── Lifecycle ──────────────────────────────────────────────────────────────

def installed() {
    log.debug "Ketone Tracker installed"
    initialize()
}

def updated() {
    log.debug "Ketone Tracker updated"
    unsubscribe()
    unschedule()
    initialize()
}

def initialize() {
    if (!state.token) {
        try { createAccessToken() } catch (e) {
            log.warn "OAuth not enabled – enable OAuth in App Settings to use the HTTP endpoint"
        }
    }
    if (reminderTime) {
        schedule(reminderTime, "sendTestReminder")
    }
    log.debug "Ketone Tracker ready. Endpoint: ${apiServerUrl}/api/smartapps/installations/${app.id}/analyze"
}

// ── HTTP Mappings ──────────────────────────────────────────────────────────

mappings {
    path("/analyze") {
        action: [POST: "receiveImage"]
    }
    path("/manual") {
        action: [POST: "manualEntry"]
    }
    path("/history") {
        action: [GET: "getHistory"]
    }
}

// ── Endpoint Handlers ──────────────────────────────────────────────────────

/**
 * POST /analyze
 * Body: { "imageUrl": "https://..." }
 *    or { "imageBase64": "<base64 JPEG/PNG>" }
 *
 * Calls Google Cloud Vision to get dominant colors, maps to ketone level.
 */
def receiveImage() {
    def body = request.JSON
    if (!body) {
        httpError(400, "Request body must be JSON")
        return
    }

    def imageSource
    def requestBody

    if (body.imageUrl) {
        imageSource = "url"
        requestBody = buildVisionRequestFromUrl(body.imageUrl)
    } else if (body.imageBase64) {
        imageSource = "base64"
        requestBody = buildVisionRequestFromBase64(body.imageBase64)
    } else {
        httpError(400, "Provide 'imageUrl' or 'imageBase64' in the request body")
        return
    }

    log.debug "Ketone Tracker: calling Vision API for ${imageSource} image"

    def result = [success: false, level: null, status: null]

    try {
        httpPostJson(
            uri: "https://vision.googleapis.com",
            path: "/v1/images:annotate",
            query: [key: visionApiKey],
            body: requestBody
        ) { resp ->
            if (resp.status == 200) {
                def colors = resp.data?.responses?.getAt(0)?.imagePropertiesAnnotation?.dominantColors?.colors
                if (colors) {
                    def level  = colorToKetoneLevel(colors)
                    def status = levelToStatus(level)
                    updateSensor(level)
                    sendKetoneNotification(level, status)
                    saveToHistory(level, status)
                    result = [success: true, level: level, status: status,
                              message: "Ketone level recorded: ${level} mmol/L (${status})"]
                } else {
                    result = [success: false, message: "Could not detect colors in image"]
                }
            } else {
                log.error "Vision API returned ${resp.status}"
                result = [success: false, message: "Vision API error: ${resp.status}"]
            }
        }
    } catch (Exception e) {
        log.error "Vision API call failed: ${e.message}"
        result = [success: false, message: "Vision API call failed: ${e.message}"]
    }

    render contentType: "application/json", data: groovy.json.JsonOutput.toJson(result)
}

/**
 * POST /manual
 * Body: { "level": 1.5 }
 *
 * Manually record a ketone reading without image analysis.
 */
def manualEntry() {
    def body = request.JSON
    if (body?.level == null) {
        httpError(400, "Provide 'level' (mmol/L) in the request body")
        return
    }

    def level  = body.level as BigDecimal
    def status = levelToStatus(level)
    updateSensor(level)
    sendKetoneNotification(level, status)
    saveToHistory(level, status)

    def result = [success: true, level: level, status: status,
                  message: "Manual entry recorded: ${level} mmol/L (${status})"]
    render contentType: "application/json", data: groovy.json.JsonOutput.toJson(result)
}

/**
 * GET /history
 * Returns the last 30 readings.
 */
def getHistory() {
    def history = state.history ?: []
    render contentType: "application/json", data: groovy.json.JsonOutput.toJson(history)
}

// ── Vision API helpers ─────────────────────────────────────────────────────

private buildVisionRequestFromUrl(String url) {
    return [
        requests: [[
            image: [source: [imageUri: url]],
            features: [[type: "IMAGE_PROPERTIES", maxResults: 10]]
        ]]
    ]
}

private buildVisionRequestFromBase64(String base64) {
    return [
        requests: [[
            image: [content: base64],
            features: [[type: "IMAGE_PROPERTIES", maxResults: 10]]
        ]]
    ]
}

/**
 * Maps the dominant colors returned by Vision API to a ketone level in mmol/L.
 *
 * Urine ketone strip color scale (Ketostix / similar):
 *   Negative  (~beige)   → 0.0 mmol/L  hue ~30–50°, low saturation
 *   Trace     (~lt pink) → 0.5 mmol/L  hue ~340–360°, low saturation
 *   Small     (~pink)    → 1.5 mmol/L  hue ~330–350°, medium saturation
 *   Moderate  (~purple)  → 4.0 mmol/L  hue ~280–310°, medium saturation
 *   Large     (~dk purp) → 8.0 mmol/L  hue ~260–290°, high saturation
 */
private BigDecimal colorToKetoneLevel(List colors) {
    // Sort by score descending, take the top dominant color
    def dominant = colors.sort { -(it.score ?: 0) }.first()
    def r = (dominant.color?.red   ?: 0) as int
    def g = (dominant.color?.green ?: 0) as int
    def b = (dominant.color?.blue  ?: 0) as int

    log.debug "Dominant color RGB: R=${r} G=${g} B=${b}"

    def hsv = rgbToHsv(r, g, b)
    def hue  = hsv[0]   // 0–360
    def sat  = hsv[1]   // 0–1
    def val  = hsv[2]   // 0–1

    log.debug "HSV: H=${hue} S=${sat} V=${val}"

    // Low saturation beige/tan → negative
    if (sat < 0.20) return 0.0

    // Purple range (high ketones)
    if (hue >= 260 && hue < 290 && sat >= 0.40) return 8.0
    if (hue >= 275 && hue < 320 && sat >= 0.30) return 4.0

    // Pink/magenta range (moderate ketones)
    if (hue >= 320 || hue < 10) {
        if (sat >= 0.40) return 1.5
        return 0.5
    }

    // Reddish tones — trace
    if (hue >= 350 || hue < 20) return 0.5

    // Default — negative
    return 0.0
}

private List rgbToHsv(int r, int g, int b) {
    def rf = r / 255.0
    def gf = g / 255.0
    def bf = b / 255.0

    def cmax = [rf, gf, bf].max()
    def cmin = [rf, gf, bf].min()
    def delta = cmax - cmin

    def h = 0.0
    if (delta != 0) {
        if (cmax == rf) h = 60 * (((gf - bf) / delta) % 6)
        else if (cmax == gf) h = 60 * (((bf - rf) / delta) + 2)
        else h = 60 * (((rf - gf) / delta) + 4)
    }
    if (h < 0) h += 360

    def s = cmax == 0 ? 0 : delta / cmax
    return [h, s, cmax]
}

// ── Sensor / state helpers ─────────────────────────────────────────────────

private void updateSensor(BigDecimal level) {
    ketoneSensor.setKetoneLevel(level)
}

private String levelToStatus(BigDecimal level) {
    if (level < 0.5) return "negative"
    if (level < 1.5) return "trace"
    if (level < 4.0) return "small"
    if (level < 8.0) return "moderate"
    return "large"
}

private void saveToHistory(BigDecimal level, String status) {
    if (!state.history) state.history = []
    state.history << [
        timestamp: new Date().format("yyyy-MM-dd'T'HH:mm:ss", location.timeZone),
        level:     level,
        status:    status
    ]
    // Keep only the last 30 readings
    if (state.history.size() > 30) {
        state.history = state.history.takeRight(30)
    }
}

// ── Notifications ──────────────────────────────────────────────────────────

private void sendKetoneNotification(BigDecimal level, String status) {
    def shouldNotify = (notifyOnElevated && level >= 1.5) ||
                       (notifyOnHigh     && level >= 4.0)
    if (!shouldNotify) return

    def urgency = level >= 4.0 ? "HIGH" : "ELEVATED"
    def msg = "Ketone Tracker: ${urgency} ketone level detected – ${level} mmol/L (${status}). " +
              "Consider hydrating and consult your healthcare provider if levels remain elevated."

    log.info msg

    if (location.contactBookEnabled && recipients) {
        sendNotificationToContacts(msg, recipients)
    } else if (phone) {
        sendSms(phone, msg)
    } else {
        sendPush(msg)
    }
}

def sendTestReminder() {
    def msg = "Ketone Tracker: Time for your daily ketone test. Take a photo of your test strip and send it to the app."
    if (location.contactBookEnabled && recipients) {
        sendNotificationToContacts(msg, recipients)
    } else if (phone) {
        sendSms(phone, msg)
    } else {
        sendPush(msg)
    }
}
