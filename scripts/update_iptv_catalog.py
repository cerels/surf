#!/usr/bin/env python3
"""Rebuilds app/src/main/assets/iptv_catalog.tsv from iptv-org's PLAYLISTS.md.

Each line is: section <TAB> name <TAB> channel count (empty when unknown) <TAB> playlist link.
Run it from the repository root: python3 scripts/update_iptv_catalog.py
"""
import re
import urllib.request

SOURCE = "https://raw.githubusercontent.com/iptv-org/iptv/master/PLAYLISTS.md"
OUT = "app/src/main/assets/iptv_catalog.tsv"
BASE = "https://iptv-org.github.io/iptv/"

# Only the large areas: continents and the usual groupings of the Americas.
REGIONS = ["afr", "amer", "noram", "cenamer", "carib", "southam", "latam", "eur", "asia", "mideast", "oce"]

ROW = re.compile(r"<tr><td[^>]*>(.*?)</td><td[^>]*>(\d+)</td><td[^>]*><code>(\S+?)</code>")
ITEM = re.compile(r"^- (.+?) <code>(\S+?)</code>")


def main():
    text = urllib.request.urlopen(SOURCE, timeout=30).read().decode("utf-8")
    rows = []
    regions = {}
    for line in text.splitlines():
        row = ROW.search(line)
        if row:
            name, count, url = row.groups()
            section = url[len(BASE):].split("/")[0]
            if section in ("categories", "languages"):
                rows.append((section, name, count, url))
            continue
        item = ITEM.match(line)
        if not item:
            continue
        name, url = item.groups()
        if "/countries/" in url:
            rows.append(("countries", name, "", url))
        elif "/regions/" in url:
            regions[url.rsplit("/", 1)[1].removesuffix(".m3u")] = (name, url)
    for code in REGIONS:
        name, url = regions[code]
        rows.append(("regions", name, "", url))
    with open(OUT, "w", encoding="utf-8") as out:
        for row in rows:
            out.write("\t".join(row) + "\n")
    print(f"Wrote {len(rows)} playlists to {OUT}")


if __name__ == "__main__":
    main()
