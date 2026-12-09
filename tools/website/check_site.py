#!/usr/bin/env python3
"""Check local page anchors and assets before producing the Pages artifact."""
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import unquote, urlsplit
import re
import struct
import sys

ROOT = Path(__file__).resolve().parents[2]
DOCS = ROOT / 'docs'

class Page(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.ids = set()
        self.links = []
        self.static_views = set()
        self.errors = []

    def handle_starttag(self, tag, attributes):
        attrs = dict(attributes)
        if 'data-view' in attrs and 'data-static' in attrs:
            self.static_views.add(attrs['data-view'])
        if 'id' in attrs:
            if attrs['id'] in self.ids:
                self.errors.append(f"Duplicate ID: {attrs['id']}")
            self.ids.add(attrs['id'])
        if tag == 'img' and 'alt' not in attrs:
            self.errors.append('Image missing alt attribute')
        for name in ('href', 'src', 'data-full-image'):
            if attrs.get(name):
                self.links.append(attrs[name])

page = Page()
page.feed((DOCS / 'index.html').read_text())
for link in page.links:
    url = urlsplit(link)
    if url.scheme or url.netloc:
        continue
    if url.path:
        target = (DOCS / unquote(url.path)).resolve()
        if not target.is_relative_to(DOCS) or not target.is_file():
            page.errors.append(f'Missing or out-of-site asset: {link}')
    elif url.fragment and unquote(url.fragment) not in page.ids:
        page.errors.append(f'Missing section: {link}')
script = (DOCS / 'assets/site.js').read_text()
views = re.findall(r"^    '([a-z-]+)': \[", script, re.MULTILINE)
for key in views:
    image = DOCS / 'assets/screenshots' / f'{key}.png'
    if not image.is_file() or image.read_bytes()[:8] != b'\x89PNG\r\n\x1a\n':
        page.errors.append(f'Missing or invalid gallery PNG: {key}')
    if key in page.static_views:
        continue
    animation = image.with_name(f'{key}-motion.png')
    if not animation.is_file():
        page.errors.append(f'Missing gallery animation: {key}')
        continue
    with animation.open('rb') as file:
        header = file.read(49)
    if len(header) != 49 or header[:8] != b'\x89PNG\r\n\x1a\n' or header[37:41] != b'acTL':
        page.errors.append(f'Invalid gallery animation: {key}')
        continue
    frame_count, plays = struct.unpack_from('>II', header, 41)
    if frame_count < 2 or plays != 0:
        page.errors.append(f'Gallery animation must have multiple frames and loop: {key}')
if page.errors:
    sys.exit('\n'.join(page.errors))
print(f'Website OK: {len(page.ids)} unique IDs, {len(page.links)} references, {len(views)} gallery views.')
