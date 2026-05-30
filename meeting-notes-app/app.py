#!/usr/bin/env python3
"""Generate structured meeting notes from an audio recording."""

import argparse
import sys
from pathlib import Path

import anthropic
import openai

SUPPORTED_FORMATS = {".mp3", ".mp4", ".m4a", ".wav", ".ogg", ".flac", ".webm"}

MEETING_NOTES_PROMPT = """\
You are an expert meeting note taker. Based on this transcript from a meeting \
recording, create comprehensive, well-structured meeting notes.

Transcript:
{transcript}

Produce the notes in this exact format:

# Meeting Notes

## Summary
[2-3 sentence overview of what was discussed]

## Attendees
[Names mentioned, or "Not identified" if none]

## Key Discussion Points
[Bullet points of the main topics covered]

## Decisions Made
[Decisions reached, or "None recorded" if none]

## Action Items
[Each item as: - [ ] Task (Owner: Name if mentioned), or "None recorded" if none]

## Next Steps
[Follow-up plans or next meeting info, or "None mentioned" if none]

Be concise but thorough. Write for someone who was not in the meeting.\
"""


def transcribe_audio(audio_path: Path) -> str:
    client = openai.OpenAI()
    with open(audio_path, "rb") as f:
        result = client.audio.transcriptions.create(model="whisper-1", file=f)
    return result.text


def generate_notes(transcript: str) -> str:
    client = anthropic.Anthropic()
    message = client.messages.create(
        model="claude-sonnet-4-6",
        max_tokens=2048,
        messages=[
            {
                "role": "user",
                "content": MEETING_NOTES_PROMPT.format(transcript=transcript),
            }
        ],
    )
    return message.content[0].text


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Turn an audio recording into structured meeting notes."
    )
    parser.add_argument("audio_file", help="Path to the audio recording")
    parser.add_argument(
        "-o",
        "--output",
        metavar="FILE",
        help="Save meeting notes to this file (default: print to stdout)",
    )
    parser.add_argument(
        "--transcript-only",
        action="store_true",
        help="Print the raw transcript without generating notes",
    )
    parser.add_argument(
        "--from-transcript",
        metavar="FILE",
        help="Skip transcription; generate notes from an existing transcript file",
    )
    args = parser.parse_args()

    if args.from_transcript:
        transcript_path = Path(args.from_transcript)
        if not transcript_path.exists():
            sys.exit(f"Error: transcript file not found: {transcript_path}")
        transcript = transcript_path.read_text(encoding="utf-8")
        print("Using provided transcript.", file=sys.stderr)
    else:
        audio_path = Path(args.audio_file)
        if not audio_path.exists():
            sys.exit(f"Error: file not found: {audio_path}")
        if audio_path.suffix.lower() not in SUPPORTED_FORMATS:
            sys.exit(
                f"Error: unsupported format '{audio_path.suffix}'. "
                f"Supported: {', '.join(sorted(SUPPORTED_FORMATS))}"
            )
        print(f"Transcribing {audio_path.name} ...", file=sys.stderr)
        transcript = transcribe_audio(audio_path)
        print("Transcription complete.", file=sys.stderr)

    if args.transcript_only:
        output = transcript
    else:
        print("Generating meeting notes ...", file=sys.stderr)
        output = generate_notes(transcript)

    if args.output:
        out_path = Path(args.output)
        out_path.write_text(output, encoding="utf-8")
        print(f"Meeting notes saved to: {out_path}", file=sys.stderr)
    else:
        print(output)


if __name__ == "__main__":
    main()
