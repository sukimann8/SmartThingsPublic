#!/usr/bin/env python3
"""
Download all images from a webpage.
Usage:
    python download_images.py [URL] [--output DIR] [--delay SECONDS]

Examples:
    python download_images.py https://www.themovieshop.com
    python download_images.py https://www.themovieshop.com/movies --output ./posters --delay 1
"""

import argparse
import os
import re
import time
import urllib.parse
from pathlib import Path

import urllib3

import requests
from bs4 import BeautifulSoup

urllib3.disable_warnings(urllib3.exceptions.InsecureRequestWarning)

HEADERS = {
    "User-Agent": (
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
        "AppleWebKit/537.36 (KHTML, like Gecko) "
        "Chrome/124.0.0.0 Safari/537.36"
    ),
    "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
    "Accept-Language": "en-US,en;q=0.9",
    "Accept-Encoding": "gzip, deflate, br",
    "Connection": "keep-alive",
    "Upgrade-Insecure-Requests": "1",
}

IMAGE_EXTENSIONS = {".jpg", ".jpeg", ".png", ".gif", ".webp", ".svg", ".avif", ".bmp"}


def fetch_page(url: str, session: requests.Session) -> str | None:
    try:
        resp = session.get(url, headers=HEADERS, timeout=20, verify=False)
        resp.raise_for_status()
        return resp.text
    except requests.HTTPError as e:
        print(f"[ERROR] HTTP {e.response.status_code} fetching page: {url}")
        if e.response.status_code == 403:
            print("       Site is blocking automated requests. Try the --playwright flag.")
        return None
    except requests.RequestException as e:
        print(f"[ERROR] Could not fetch page: {e}")
        return None


CHROMIUM_PATHS = [
    "/opt/pw-browsers/chromium-1194/chrome-linux/chrome",
    "/usr/bin/chromium-browser",
    "/usr/bin/chromium",
    "/usr/bin/google-chrome",
]


def _find_chromium() -> str | None:
    for path in CHROMIUM_PATHS:
        if os.path.isfile(path):
            return path
    return None


def fetch_page_playwright(url: str) -> str | None:
    try:
        from playwright.sync_api import sync_playwright
    except ImportError:
        print("[ERROR] Playwright not installed. Run: pip install playwright && playwright install chromium")
        return None

    chromium_path = _find_chromium()
    launch_kwargs = {"headless": True}
    if chromium_path:
        print(f"[INFO] Using Chromium at: {chromium_path}")
        launch_kwargs["executable_path"] = chromium_path

    print("[INFO] Using Playwright (headless browser) to load page...")
    with sync_playwright() as p:
        browser = p.chromium.launch(**launch_kwargs)
        context = browser.new_context(
            user_agent=HEADERS["User-Agent"],
            ignore_https_errors=True,
        )
        page = context.new_page()
        try:
            page.goto(url, wait_until="domcontentloaded", timeout=30000)
            # Extra wait so lazy-loaded images have time to appear
            page.wait_for_timeout(3000)
            content = page.content()
        finally:
            context.close()
            browser.close()
    return content


def extract_image_urls(html: str, base_url: str) -> list[str]:
    soup = BeautifulSoup(html, "html.parser")
    urls = set()

    # Standard <img> tags — also check data-src / data-lazy-src for lazy-loaded images
    for img in soup.find_all("img"):
        for attr in ("src", "data-src", "data-lazy-src", "data-original"):
            val = img.get(attr)
            if val:
                urls.add(val.strip())

    # <source> tags inside <picture> elements
    for source in soup.find_all("source"):
        srcset = source.get("srcset", "")
        for part in srcset.split(","):
            candidate = part.strip().split()[0]
            if candidate:
                urls.add(candidate)

    # Anchor tags that link directly to image files
    for a in soup.find_all("a", href=True):
        href = a["href"].strip()
        ext = Path(urllib.parse.urlparse(href).path).suffix.lower()
        if ext in IMAGE_EXTENSIONS:
            urls.add(href)

    # Resolve all URLs relative to the base page URL
    resolved = []
    for url in urls:
        if url.startswith("data:"):
            continue  # skip inline data URIs
        full = urllib.parse.urljoin(base_url, url)
        resolved.append(full)

    return sorted(set(resolved))


def sanitize_filename(url: str) -> str:
    path = urllib.parse.urlparse(url).path
    name = os.path.basename(path) or "image"
    # Remove query strings baked into the name
    name = re.sub(r"[?#&=].*", "", name)
    # Keep only safe characters
    name = re.sub(r"[^\w.\-]", "_", name)
    return name or "image"


def download_image(url: str, output_dir: Path, session: requests.Session) -> bool:
    filename = sanitize_filename(url)
    dest = output_dir / filename

    # Avoid overwriting: append a counter if the name already exists
    counter = 1
    stem = dest.stem
    suffix = dest.suffix
    while dest.exists():
        dest = output_dir / f"{stem}_{counter}{suffix}"
        counter += 1

    try:
        resp = session.get(url, headers=HEADERS, timeout=30, stream=True, verify=False)
        resp.raise_for_status()
        content_type = resp.headers.get("Content-Type", "")
        if "image" not in content_type and not any(url.lower().endswith(e) for e in IMAGE_EXTENSIONS):
            print(f"[SKIP] Not an image ({content_type}): {url}")
            return False

        with open(dest, "wb") as f:
            for chunk in resp.iter_content(chunk_size=8192):
                f.write(chunk)
        print(f"[OK]   {dest.name}")
        return True

    except requests.RequestException as e:
        print(f"[FAIL] {url} — {e}")
        return False


def main():
    parser = argparse.ArgumentParser(description="Download all images from a webpage.")
    parser.add_argument("url", nargs="?", default="https://www.themovieshop.com",
                        help="Page URL to scrape (default: https://www.themovieshop.com)")
    parser.add_argument("--output", "-o", default="./downloaded_images",
                        help="Directory to save images (default: ./downloaded_images)")
    parser.add_argument("--delay", "-d", type=float, default=0.5,
                        help="Seconds to wait between image downloads (default: 0.5)")
    parser.add_argument("--playwright", action="store_true",
                        help="Use Playwright headless browser (bypasses JS rendering / some 403s)")
    args = parser.parse_args()

    output_dir = Path(args.output)
    output_dir.mkdir(parents=True, exist_ok=True)

    print(f"[INFO] Fetching page: {args.url}")
    session = requests.Session()

    if args.playwright:
        html = fetch_page_playwright(args.url)
    else:
        html = fetch_page(args.url, session)

    if not html:
        print("[ABORT] Could not retrieve page content.")
        return

    image_urls = extract_image_urls(html, args.url)
    print(f"[INFO] Found {len(image_urls)} image URL(s). Saving to: {output_dir}/\n")

    if not image_urls:
        print("[INFO] No images found. The page may use JavaScript to load content.")
        print("       Try running with --playwright to render JavaScript.")
        return

    success = 0
    for url in image_urls:
        if download_image(url, output_dir, session):
            success += 1
        if args.delay > 0:
            time.sleep(args.delay)

    print(f"\n[DONE] Downloaded {success}/{len(image_urls)} images to '{output_dir}/'")


if __name__ == "__main__":
    main()
