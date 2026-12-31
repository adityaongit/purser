#!/usr/bin/env python3
"""Downloads shop and bank logos into res/drawable-nodpi, so the app itself never asks a server for one.

Run it only to add or refresh a logo; the results are committed. Shops come from their Play Store
icon, banks from the MIT-licensed nkscoder-indian-banks package. The logos are their owners'
trademarks, used only to show who was paid. After adding one, name it in ui/kit/Logos.kt too.
Needs Pillow. Usage: scripts/fetch-logos.py [name ...]
"""
import io, json, os, re, sys, urllib.request, zipfile
from concurrent.futures import ThreadPoolExecutor
from PIL import Image, ImageChops, ImageDraw

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/res/drawable-nodpi")
SHOPS = {
    "swiggy": "in.swiggy.android", "zomato": "com.application.zomato", "blinkit": "com.grofers.customerapp", "zepto": "com.zeptoconsumerapp",
    "bigbasket": "com.bigbasket.mobileapp", "jiomart": "com.jpl.jiomart", "licious": "com.licious", "uber": "com.ubercab", "ola": "com.olacabs.customer",
    "rapido": "com.rapido.passenger", "irctc": "cris.org.in.prs.ima", "redbus": "in.redbus.android", "makemytrip": "com.makemytrip", "goibibo": "com.goibibo",
    "indigo": "in.goindigo.android", "airbnb": "com.airbnb.android", "oyo": "com.oyo.consumer", "amazon": "in.amazon.mShop.android.shopping",
    "flipkart": "com.flipkart.android", "myntra": "com.myntra.android", "meesho": "com.meesho.supply", "ajio": "com.ril.ajio", "nykaa": "com.fsn.nykaa",
    "decathlon": "com.decathlon.app", "ikea": "com.ingka.ikea.app", "lenskart": "com.lenskart.app", "netflix": "com.netflix.mediaclient",
    "spotify": "com.spotify.music", "youtube": "com.google.android.youtube", "hotstar": "in.startv.hotstar", "primevideo": "com.amazon.avod.thirdpartyclient",
    "google": "com.google.android.googlequicksearchbox", "chatgpt": "com.openai.chatgpt", "claude": "com.anthropic.claude", "bookmyshow": "com.bt.bms",
    "airtel": "com.myairtelapp", "jio": "com.jio.myjio", "vi": "com.mventus.selfcare.activity", "phonepe": "com.phonepe.app", "paytm": "net.one97.paytm",
    "gpay": "com.google.android.apps.nbu.paisa.user", "cred": "com.dreamplug.androidapp", "apollo": "com.apollo.patientapp",
    "tata1mg": "com.aranoah.healthkart.plus", "netmeds": "com.NetmedsMarketplace.Netmeds", "starbucks": "com.starbucks.in", "dominos": "com.Dominos",
    "mcdonalds": "com.il.mcdelivery", "kfc": "com.yum.kfc", "pizzahut": "com.yum.pizzahut", "indianoil": "cx.indianoil.in", "hpcl": "com.drivetrackplusrefuel",
    "shell": "com.shell.sitibv.retail", "urbancompany": "com.urbanclap.urbanclap", "steam": "com.valvesoftware.android.steam.community",
    # Banks the package lacks a square mark for.
    "federal": "com.fedmobile", "southindian": "com.SIBMobile", "jupiter": "money.jupiter", "slice": "indwin.c3.shareapp",
}
BANK_APPS = {"federal", "southindian", "jupiter", "slice"}
BANKS = {
    "sbi": "State Bank of India", "hdfc": "HDFC Bank", "icici": "ICICI Bank", "axis": "Axis bank", "kotak": "Kotak Mahindra Bank", "pnb": "Punjab National Bank",
    "bob": "Bank of Baroda", "canara": "Canara Bank", "union": "Union Bank", "idfc": "IDFC Bank", "indusind": "Induslnd Bank", "yes": "Yes Bank",
    "au": "AU Small Finance Bank", "rbl": "RBL Bank", "idbi": "IDBI Bank", "indian": "Indian Bank", "boi": "Bank of India", "central": "Central Bank of India",
    "iob": "Indian Overseas Bank", "bandhan": "Bandhan Bank", "karnataka": "Karnataka Bank", "hsbc": "HSBC Bank", "stanchart": "Standard Chartered Bank",
    "amex": "American Express", "dbs": "DBS Bank", "citi": "Citi Bank",
}


def get(url):
    return urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"}), timeout=30).read()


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


def shop(item):
    name, package = item
    page = get(f"https://play.google.com/store/apps/details?id={package}&hl=en_IN&gl=IN").decode("utf8", "ignore")
    icon = re.search(r'property="og:image" content="([^"=]+)', page)
    if not icon:
        return print("No icon for", name, package)
    data = get(icon[1] + "=w288-h288")
    if name in BANK_APPS:
        mark(name, data, disc=True)
    else:
        save(name, data, 0.72 if name == "bigbasket" else 1)


only = set(sys.argv[1:])
os.makedirs(OUT, exist_ok=True)
with ThreadPoolExecutor(8) as pool:
    list(pool.map(shop, [i for i in SHOPS.items() if not only or i[0] in only]))
banks = {k: v for k, v in BANKS.items() if not only or k in only}
if banks:
    files = json.loads(get("https://pypi.org/pypi/nkscoder-indian-banks/1.0.2/json"))["urls"]
    package = zipfile.ZipFile(io.BytesIO(get(next(f["url"] for f in files if f["url"].endswith(".whl")))))
    for name, file in banks.items():
        mark(name, package.read(f"indian_banks/logos/{file}.png"))
print(len(os.listdir(OUT)), "files,", sum(e.stat().st_size for e in os.scandir(OUT)) // 1024, "KB")
