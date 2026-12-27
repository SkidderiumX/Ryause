#!/usr/bin/env python3
"""
Serve a static site locally on port 3000.

Usage:
    python serve.py                 # serve the Official Site (default)
    python serve.py docs            # serve Ryause Docs
    python serve.py site            # serve the Official Site
    python serve.py --dir PATH      # serve an arbitrary folder
    python serve.py docs 3000       # custom port

Shortcut names: site -> "Ryause Official Site", docs -> "Ryause Docs".
Press Ctrl+C to stop. Requires only Python 3 (standard library).
"""

from __future__ import annotations

import argparse
import functools
import http.server
import socketserver
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SHORTCUTS = {
    "site": "Ryause Official Site",
    "official-site": "Ryause Official Site",
    "docs": "Ryause Docs",
}
DEFAULT_SITE = "Ryause Official Site"


class Handler(http.server.SimpleHTTPRequestHandler):
    extensions_map = {**http.server.SimpleHTTPRequestHandler.extensions_map, ".md": "text/markdown"}

    def log_message(self, format: str, *args) -> None:  # keep output clean
        sys.stdout.write("[serve] %s - %s\n" % (self.address_string(), format % args))


def resolve_target(value: str) -> Path:
    path = Path(value)
    if path.exists():
        return path.resolve()
    lowered = value.lower()
    if lowered in SHORTCUTS:
        candidate = ROOT / SHORTCUTS[lowered]
        if candidate.is_dir():
            return candidate.resolve()
    candidate = ROOT / value
    if candidate.is_dir():
        return candidate.resolve()
    return path.resolve()


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Serve a static site locally (default: Official Site on port 3000).",
        add_help=True,
    )
    parser.add_argument(
        "target",
        nargs="?",
        default=DEFAULT_SITE,
        help="folder to serve, or a shortcut: site / docs (default: %(default)s)",
    )
    parser.add_argument("port", nargs="?", type=int, default=3000, help="port (default: 3000)")
    parser.add_argument("--dir", dest="dir", default=None, help="folder to serve (overrides target)")
    parser.add_argument("--host", default="127.0.0.1", help="bind host (default: 127.0.0.1)")
    args = parser.parse_args()

    directory = resolve_target(args.dir or args.target)
    if not directory.is_dir():
        print(f"error: folder not found: {directory}", file=sys.stderr)
        print("examples:", file=sys.stderr)
        print("  python serve.py            # Official Site", file=sys.stderr)
        print("  python serve.py docs       # Ryause Docs", file=sys.stderr)
        print("  python serve.py --dir .    # current folder", file=sys.stderr)
        return 2

    handler = functools.partial(Handler, directory=str(directory))
    try:
        with socketserver.ThreadingTCPServer((args.host, args.port), handler) as httpd:
            httpd.allow_reuse_address = True
            url = f"http://{args.host}:{args.port}/"
            print(f"Serving {directory}")
            print(f"  -> {url}")
            print("Press Ctrl+C to stop.")
            try:
                httpd.serve_forever()
            except KeyboardInterrupt:
                print("\nStopped.")
    except OSError as exc:
        print(f"error: could not bind {args.host}:{args.port} ({exc})", file=sys.stderr)
        print("Is something already on port 3000? Try: python serve.py docs 3001", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
