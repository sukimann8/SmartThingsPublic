# Setup Guide

## 1. Install dependencies

```bash
cd picture-to-sheets
pip install -r requirements.txt
```

## 2. Get an Anthropic API key

Sign up at https://console.anthropic.com and copy your API key.

## 3. Set up Google Sheets API

1. Go to https://console.cloud.google.com
2. Create a new project (or use an existing one)
3. Enable the **Google Sheets API**
4. Go to **IAM & Admin → Service Accounts → Create Service Account**
5. Give it any name, click through
6. Click the service account → **Keys → Add Key → JSON**
7. Download the JSON file and save it as `credentials.json` in this folder

## 4. Share your Google Sheet with the service account

1. Create a new Google Sheet (or open an existing one)
2. Copy the **Sheet ID** from the URL:
   `https://docs.google.com/spreadsheets/d/`**`THIS_IS_THE_ID`**`/edit`
3. In the sheet, click **Share** and add the service account email
   (found in `credentials.json` as `"client_email"`) with **Editor** access

## 5. Configure environment

```bash
cp .env.example .env
# Edit .env with your API key and sheet ID
```

## 6. Run the app

```bash
# Load env vars and start Flask
export $(cat .env | xargs) && python app.py
```

Then open http://localhost:5000 in your browser.

## Usage

1. Click **Click or tap to upload** to select a photo of your meter,
   or click **Open Camera** to snap a photo directly
2. Click **Analyze & Log**
3. The app reads the meter display using AI and logs the result to your sheet

The sheet "Readings" will be created automatically with these columns:
| Logged At | Meter Date | Meter Time | Type | Value | Unit | Notes |
