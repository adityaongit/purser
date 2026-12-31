#!/usr/bin/env python3
"""Downloads the logos of shops and banks into res/drawable-nodpi, so the app never asks a server for one.

Reads scripts/shops.txt, gets the logos that are missing and writes ui/kit/ShopLogos.kt. Banks come
from the MIT-licensed nkscoder-indian-banks package. The logos are their owners' trademarks, used
only to show who was paid. Needs Pillow.
Usage: scripts/fetch-logos.py [name ...], with names to get those again.
"""
import io, json, os, re, sys, time, urllib.error, urllib.parse, urllib.request, zipfile
from concurrent.futures import ThreadPoolExecutor
from PIL import Image, ImageChops, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = f"{HERE}/../app/src/main/res/drawable-nodpi"
CODE = f"{HERE}/../app/src/main/java/dev/adityaongit/expenses/ui/kit/ShopLogos.kt"

# Banks the package lacks a square mark for.
BANK_APPS = {"federal": "com.fedmobile", "southindian": "com.SIBMobile", "jupiter": "money.jupiter", "slice": "indwin.c3.shareapp"}
BANKS = {
    "sbi": "State Bank of India", "hdfc": "HDFC Bank", "icici": "ICICI Bank", "axis": "Axis bank", "kotak": "Kotak Mahindra Bank", "pnb": "Punjab National Bank",
    "bob": "Bank of Baroda", "canara": "Canara Bank", "union": "Union Bank", "idfc": "IDFC Bank", "indusind": "Induslnd Bank", "yes": "Yes Bank",
    "au": "AU Small Finance Bank", "rbl": "RBL Bank", "idbi": "IDBI Bank", "indian": "Indian Bank", "boi": "Bank of India", "central": "Central Bank of India",
    "iob": "Indian Overseas Bank", "bandhan": "Bandhan Bank", "karnataka": "Karnataka Bank", "hsbc": "HSBC Bank", "stanchart": "Standard Chartered Bank",
    "amex": "American Express", "dbs": "DBS Bank", "citi": "Citi Bank",
}


def get(url):
    return urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"}), timeout=20).read()


def save(name, data, scale):
    """[scale] leaves room for the round crop. The gap is filled with the logo's own ground, or white."""
    im = Image.open(io.BytesIO(data)).convert("RGBA").resize((144, 144), Image.LANCZOS)
    edge = [im.getpixel(p) for p in ((72, 4), (72, 139), (4, 72), (139, 72))]
    plain = max(max(c) - min(c) for c in zip(*edge)) < 24
    if scale == 1 and plain and edge[0][3] > 250:
        ground, scale = edge[0][:3], 0.84  # a full square of one colour
    else:
        ground = (255, 255, 255)
    size = round(144 * scale)
    im = im.resize((size, size), Image.LANCZOS)
    tile = Image.new("RGB", (144, 144), ground)
    tile.paste(im, ((144 - size) // 2,) * 2, im)
    tile.save(f"{OUT}/logo_{name}.webp", quality=90, method=6)


def mark(name, data, disc=False):
    """A bank's mark on nothing, so it sits on a light or a dark row. [disc]: an app icon, cut round."""
    im = Image.open(io.BytesIO(data)).convert("RGBA")
    if disc:
        im = im.resize((144, 144), Image.LANCZOS)
        cut = Image.new("L", (576, 576), 0)
        ImageDraw.Draw(cut).ellipse((0, 0, 575, 575), fill=255)
        im.putalpha(ImageChops.multiply(im.getchannel("A"), cut.resize((144, 144), Image.LANCZOS)))
    else:
        # White around the mark goes; white inside it stays.
        for corner in ((0, 0), (im.width - 1, 0), (0, im.height - 1), (im.width - 1, im.height - 1)):
            if min(im.getpixel(corner)) > 235:
                ImageDraw.floodfill(im, corner, (255, 255, 255, 0), thresh=60)
        im = im.crop(im.getchannel("A").point(lambda a: 255 * (a > 16)).getbbox())
        fit = 140 / max(im.size)
        im = im.resize((round(im.width * fit), round(im.height * fit)), Image.LANCZOS)
        tile = Image.new("RGBA", (144, 144))
        tile.paste(im, ((144 - im.width) // 2, (144 - im.height) // 2))
        im = tile
    im.save(f"{OUT}/logo_{name}.webp", quality=90, method=6)


def store_page(package):
    """Its page in the Play Store, which turns away anyone who asks too fast. Blank when it has none."""
    for wait in (5, 15, 30, 0):
        try:
            return get(f"https://play.google.com/store/apps/details?id={package}&hl=en_IN&gl=IN").decode("utf8", "ignore")
        except urllib.error.HTTPError as e:
            if e.code != 429:
                break
            time.sleep(wait)
    return ""


def store_icon(package):
    icon = re.search(r'property="og:image" content="([^"=]+)', store_page(package))
    return icon and get(icon[1] + "=w288-h288")


def site_icon(domain):
    """The largest icon a website gives: the one for phones when it has it, else what Google has for its tab."""
    links = []
    for host in (domain, "www." + domain):
        try:
            page = get("https://" + host).decode("utf8", "ignore")
        except Exception:
            continue
        for tag in re.findall(r"<link[^>]+>", page):
            href = re.search(r"""href=["']?([^"' >]+)""", tag)
            if href and re.search(r"""rel=["']?[^"'>]*icon""", tag) and "mask-icon" not in tag:
                links.append(urllib.parse.urljoin("https://" + host, href[1].replace("&amp;", "&")))
        break
    links += [f"https://{domain}/apple-touch-icon.png", f"https://www.google.com/s2/favicons?domain={domain}&sz=256"]
    best = None
    for link in dict.fromkeys(links):
        try:
            data = get(link)
            size = min(Image.open(io.BytesIO(data)).size)
        except Exception:
            continue
        if size >= 57 and (best is None or size > best[0]):
            best = (size, data)
    return best and best[1]


def shop(row):
    name, source, _ = row
    try:
        data = site_icon(source[1:]) if source[0] == "@" else store_icon(source)
        if data:
            return save(name, data, 0.72 if name == "bigbasket" else 1)
    except Exception as e:
        print(name, e)
    print("No logo for", name, source)


def shops():
    """The rows of shops.txt, and those under its last heading, the payment companies, apart."""
    lists = [[]]
    for line in open(f"{HERE}/shops.txt"):
        if line.startswith("# Payment"):
            lists.append([])
        elif line.strip() and line[0] != "#":
            name, source, words = line.split(None, 2)
            lists[-1].append((name, source, words.strip()))
    return lists


def write_code(shops, payments):
    def rows(list_):
        return "".join(f'        Logo(R.drawable.logo_{name}, "{words}"),\n' for name, _, words in list_ if has(name))

    open(CODE, "w").write(f"""package dev.adityaongit.expenses.ui.kit

import dev.adityaongit.expenses.R

// Written by scripts/fetch-logos.py from scripts/shops.txt. Change that and run it again.

internal val Shops =
    listOf(
{rows(shops)}    )

/** Who carried the payment. They count only when no shop is named. */
internal val PaymentCompanies =
    listOf(
{rows(payments)}    )
""")


def has(name):
    return os.path.exists(f"{OUT}/logo_{name}.webp")


again = set(sys.argv[1:])
wanted = lambda name: name in again or not has(name)
os.makedirs(OUT, exist_ok=True)
lists = shops()
with ThreadPoolExecutor(8) as pool:
    list(pool.map(shop, [row for list_ in lists for row in list_ if wanted(row[0])]))
write_code(*lists)
for name, package in BANK_APPS.items():
    if wanted(name):
        mark(name, store_icon(package), disc=True)
banks = {name: file for name, file in BANKS.items() if wanted(name)}
if banks:
    files = json.loads(get("https://pypi.org/pypi/nkscoder-indian-banks/1.0.2/json"))["urls"]
    package = zipfile.ZipFile(io.BytesIO(get(next(f["url"] for f in files if f["url"].endswith(".whl")))))
    for name, file in banks.items():
        mark(name, package.read(f"indian_banks/logos/{file}.png"))
print(len(os.listdir(OUT)), "files,", sum(e.stat().st_size for e in os.scandir(OUT)) // 1024, "KB")
