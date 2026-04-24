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
 *  Ketone Sensor (Virtual)
 *
 *  Author: sukimann8
 *  Date: 2024-01-01
 *
 *  Virtual device handler that represents a ketone sensor.
 *  Updated by the Ketone Tracker SmartApp when a reading is processed from a photo.
 */

metadata {
    definition(name: "Ketone Sensor", namespace: "sukimann8", author: "sukimann8") {
        capability "Sensor"
        capability "Health Check"

        attribute "ketoneLevel", "number"      // mmol/L
        attribute "ketoneStatus", "string"     // negative, trace, small, moderate, large
        attribute "lastReading", "string"      // ISO timestamp of last reading
        attribute "trend", "string"            // rising, stable, falling

        command "setKetoneLevel", ["number"]
        command "resetReadings"
    }

    simulator {}

    tiles(scale: 2) {
        valueTile("ketoneLevel", "device.ketoneLevel", width: 2, height: 2, decoration: "flat") {
            state "default", label: '${currentValue}\nmmol/L',
                backgroundColors: [
                    [value: 0,    color: "#d3d3d3"],
                    [value: 0.5,  color: "#ffe4e1"],
                    [value: 1.5,  color: "#ffb6c1"],
                    [value: 4.0,  color: "#da70d6"],
                    [value: 8.0,  color: "#800080"]
                ]
        }

        valueTile("ketoneStatus", "device.ketoneStatus", width: 2, height: 1, decoration: "flat") {
            state "negative",  label: 'Negative',  backgroundColor: "#d3d3d3"
            state "trace",     label: 'Trace',     backgroundColor: "#ffe4e1"
            state "small",     label: 'Small',     backgroundColor: "#ffb6c1"
            state "moderate",  label: 'Moderate',  backgroundColor: "#da70d6"
            state "large",     label: 'Large',     backgroundColor: "#800080"
            state "default",   label: '${currentValue}'
        }

        valueTile("trend", "device.trend", width: 2, height: 1, decoration: "flat") {
            state "rising",  label: 'Rising ↑',  backgroundColor: "#e86d13"
            state "stable",  label: 'Stable →',  backgroundColor: "#44b621"
            state "falling", label: 'Falling ↓', backgroundColor: "#1e9cbb"
            state "default", label: '${currentValue}'
        }

        valueTile("lastReading", "device.lastReading", width: 4, height: 1, decoration: "flat") {
            state "default", label: 'Last: ${currentValue}'
        }

        main(["ketoneLevel"])
        details(["ketoneLevel", "ketoneStatus", "trend", "lastReading"])
    }
}

def installed() {
    sendEvent(name: "ketoneLevel",  value: 0,          displayed: false)
    sendEvent(name: "ketoneStatus", value: "negative", displayed: false)
    sendEvent(name: "trend",        value: "stable",   displayed: false)
    sendEvent(name: "lastReading",  value: "Never",    displayed: false)
    sendEvent(name: "checkInterval", value: 30 * 60, displayed: false,
              data: [protocol: "cloud", scheme: "untracked"])
}

def updated() {
    installed()
}

def parse(String description) {
    log.debug "Ketone Sensor parse called: ${description}"
}

def setKetoneLevel(BigDecimal level) {
    def previous = device.currentValue("ketoneLevel") as BigDecimal ?: 0
    def status    = levelToStatus(level)
    def trend     = computeTrend(previous, level)
    def now       = new Date().format("yyyy-MM-dd HH:mm", location.timeZone)

    sendEvent(name: "ketoneLevel",  value: level,  unit: "mmol/L")
    sendEvent(name: "ketoneStatus", value: status)
    sendEvent(name: "trend",        value: trend)
    sendEvent(name: "lastReading",  value: now)

    log.debug "Ketone level set to ${level} mmol/L (${status}, trend: ${trend})"
}

def resetReadings() {
    sendEvent(name: "ketoneLevel",  value: 0)
    sendEvent(name: "ketoneStatus", value: "negative")
    sendEvent(name: "trend",        value: "stable")
    sendEvent(name: "lastReading",  value: "Never")
}

private levelToStatus(BigDecimal level) {
    if (level < 0.5)  return "negative"
    if (level < 1.5)  return "trace"
    if (level < 4.0)  return "small"
    if (level < 8.0)  return "moderate"
    return "large"
}

private computeTrend(BigDecimal previous, BigDecimal current) {
    def delta = current - previous
    if (delta > 0.5)       return "rising"
    else if (delta < -0.5) return "falling"
    else                   return "stable"
}
