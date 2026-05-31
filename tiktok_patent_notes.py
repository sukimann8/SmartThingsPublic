#!/usr/bin/env python3
"""
TikTok → Patent Notes
Usage: python tiktok_patent_notes.py <tiktok_url>

Requires:
  ANTHROPIC_API_KEY environment variable
  pip install yt-dlp anthropic
"""

import argparse
import json
import os
import re
import subprocess
import sys
import tempfile


def get_transcript_from_captions(url: str) -> str | None:
    """Try to pull auto-generated captions via yt-dlp."""
    with tempfile.TemporaryDirectory() as tmpdir:
        cmd = [
            "yt-dlp",
            "--write-auto-subs",
            "--skip-download",
            "--sub-langs", "en.*",
            "--sub-format", "json3",
            "--output", f"{tmpdir}/video",
            url,
        ]
        result = subprocess.run(cmd, capture_output=True, text=True)
        if result.returncode != 0:
            return None

        # Find the downloaded subtitle file
        for fname in os.listdir(tmpdir):
            if fname.endswith(".json3"):
                with open(os.path.join(tmpdir, fname)) as f:
                    data = json.load(f)
                # json3 format: events list with segs containing text
                lines = []
                for event in data.get("events", []):
                    parts = [seg.get("utf8", "") for seg in event.get("segs", [])]
                    text = "".join(parts).strip()
                    if text and text != "\n":
                        lines.append(text)
                return " ".join(lines)

        # Fall back to vtt/srt if json3 unavailable
        cmd[6] = "vtt"
        subprocess.run(cmd, capture_output=True, text=True)
        for fname in os.listdir(tmpdir):
            if fname.endswith(".vtt"):
                with open(os.path.join(tmpdir, fname)) as f:
                    raw = f.read()
                # Strip WebVTT headers and timestamps
                text = re.sub(r"WEBVTT.*?\n\n", "", raw, flags=re.DOTALL)
                text = re.sub(r"\d{2}:\d{2}:\d{2}\.\d{3} --> .*\n", "", text)
                text = re.sub(r"<[^>]+>", "", text)
                return " ".join(text.split())

    return None


def get_transcript_via_whisper(url: str) -> str:
    """Download audio and transcribe with openai-whisper as a fallback."""
    try:
        import whisper  # type: ignore
    except ImportError:
        sys.exit(
            "No captions found and 'whisper' is not installed.\n"
            "Install with: pip install openai-whisper\n"
            "Or provide a video that has auto-generated captions."
        )

    with tempfile.TemporaryDirectory() as tmpdir:
        audio_path = os.path.join(tmpdir, "audio.mp3")
        cmd = [
            "yt-dlp",
            "-x", "--audio-format", "mp3",
            "--output", audio_path,
            url,
        ]
        result = subprocess.run(cmd, capture_output=True, text=True)
        if result.returncode != 0:
            sys.exit(f"yt-dlp audio download failed:\n{result.stderr}")

        model = whisper.load_model("base")
        result = model.transcribe(audio_path)
        return result["text"]


def extract_patent_notes(transcript: str) -> str:
    """Send the transcript to Claude and return structured patent notes."""
    try:
        import anthropic
    except ImportError:
        sys.exit("anthropic package not installed. Run: pip install anthropic")

    api_key = os.environ.get("ANTHROPIC_API_KEY")
    if not api_key:
        sys.exit("ANTHROPIC_API_KEY environment variable is not set.")

    client = anthropic.Anthropic(api_key=api_key)

    system_prompt = (
        "You are a patent analyst. Given a transcript, extract and structure "
        "all patent-relevant information into a concise note. "
        "Use this format:\n\n"
        "INVENTION TITLE: <short descriptive title>\n\n"
        "SUMMARY: <1-2 sentence plain-English description of what the invention does>\n\n"
        "NOVEL ELEMENTS:\n- <key novel features or mechanisms>\n\n"
        "POTENTIAL CLAIMS:\n- <independent claim ideas>\n\n"
        "PRIOR ART HINTS: <any existing products, patents, or techniques mentioned>\n\n"
        "INVENTOR / SOURCE: <name, handle, or context if mentioned>\n\n"
        "If the transcript contains no patentable content, say so briefly."
    )

    message = client.messages.create(
        model="claude-opus-4-8",
        max_tokens=1024,
        system=system_prompt,
        messages=[
            {
                "role": "user",
                "content": f"Transcript:\n\n{transcript}",
            }
        ],
    )
    return message.content[0].text


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Convert a TikTok video into a patent information note."
    )
    parser.add_argument("url", help="TikTok video URL")
    parser.add_argument(
        "--whisper",
        action="store_true",
        help="Force Whisper transcription even if captions are available",
    )
    args = parser.parse_args()

    print("Fetching transcript…")
    transcript: str | None = None

    if not args.whisper:
        transcript = get_transcript_from_captions(args.url)

    if not transcript:
        print("No captions found — falling back to Whisper audio transcription…")
        transcript = get_transcript_via_whisper(args.url)

    if not transcript or not transcript.strip():
        sys.exit("Could not obtain a transcript from the provided URL.")

    print(f"Transcript obtained ({len(transcript.split())} words). Analysing…\n")

    notes = extract_patent_notes(transcript)
    print("=" * 60)
    print(notes)
    print("=" * 60)


if __name__ == "__main__":
    main()
