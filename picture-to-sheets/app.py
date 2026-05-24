import os
import base64
import json
from datetime import datetime
from flask import Flask, request, jsonify, render_template
import anthropic
import gspread
from google.oauth2.service_account import Credentials

app = Flask(__name__)

SCOPES = ["https://www.googleapis.com/auth/spreadsheets"]

EXTRACT_PROMPT = """Analyze this meter/device image and extract any numeric readings displayed.

Return a JSON object with these fields (use null if not visible):
{
  "meter_date": "MM/DD or MM-DD format if shown, else null",
  "meter_time": "HH:MM format if shown, else null",
  "reading_type": "e.g. KET, GLU, BG, or whatever label is shown",
  "value": numeric value as a number,
  "unit": "unit shown e.g. mmol/L or mg/dL",
  "notes": "any other relevant text visible on the display"
}

Respond with ONLY the JSON object, no extra text."""


def get_sheets_client():
    creds_path = os.environ.get("GOOGLE_CREDENTIALS_PATH", "credentials.json")
    creds = Credentials.from_service_account_file(creds_path, scopes=SCOPES)
    return gspread.authorize(creds)


def ensure_header(worksheet):
    headers = ["Logged At", "Meter Date", "Meter Time", "Type", "Value", "Unit", "Notes"]
    first_row = worksheet.row_values(1)
    if first_row != headers:
        worksheet.insert_row(headers, 1)


def append_to_sheet(data: dict):
    client = get_sheets_client()
    sheet_id = os.environ.get("GOOGLE_SHEET_ID")
    if not sheet_id:
        raise ValueError("GOOGLE_SHEET_ID environment variable not set")

    spreadsheet = client.open_by_key(sheet_id)
    try:
        worksheet = spreadsheet.worksheet("Readings")
    except gspread.WorksheetNotFound:
        worksheet = spreadsheet.add_worksheet(title="Readings", rows=1000, cols=10)

    ensure_header(worksheet)

    row = [
        datetime.now().strftime("%Y-%m-%d %H:%M:%S"),
        data.get("meter_date") or "",
        data.get("meter_time") or "",
        data.get("reading_type") or "",
        data.get("value") if data.get("value") is not None else "",
        data.get("unit") or "",
        data.get("notes") or "",
    ]
    worksheet.append_row(row)
    return row


def extract_reading_from_image(image_bytes: bytes, mime_type: str) -> dict:
    client = anthropic.Anthropic(api_key=os.environ["ANTHROPIC_API_KEY"])
    image_b64 = base64.standard_b64encode(image_bytes).decode("utf-8")

    message = client.messages.create(
        model="claude-sonnet-4-6",
        max_tokens=512,
        messages=[
            {
                "role": "user",
                "content": [
                    {
                        "type": "image",
                        "source": {
                            "type": "base64",
                            "media_type": mime_type,
                            "data": image_b64,
                        },
                    },
                    {"type": "text", "text": EXTRACT_PROMPT},
                ],
            }
        ],
    )

    raw = message.content[0].text.strip()
    # Strip markdown code fences if present
    if raw.startswith("```"):
        raw = raw.split("```")[1]
        if raw.startswith("json"):
            raw = raw[4:]
    return json.loads(raw.strip())


@app.route("/")
def index():
    return render_template("index.html")


@app.route("/upload", methods=["POST"])
def upload():
    if "image" not in request.files:
        return jsonify({"error": "No image provided"}), 400

    file = request.files["image"]
    if file.filename == "":
        return jsonify({"error": "No file selected"}), 400

    mime_type = file.content_type or "image/jpeg"
    image_bytes = file.read()

    try:
        extracted = extract_reading_from_image(image_bytes, mime_type)
    except Exception as e:
        return jsonify({"error": f"Failed to extract data from image: {str(e)}"}), 500

    try:
        row = append_to_sheet(extracted)
    except Exception as e:
        return jsonify({"error": f"Failed to write to Google Sheets: {str(e)}", "extracted": extracted}), 500

    return jsonify({"success": True, "extracted": extracted, "row": row})


if __name__ == "__main__":
    app.run(debug=True, port=5000)
