#!/usr/bin/env python3
"""Writes res/raw/banks.txt, the banks offered when adding an account: every bank live on UPI.

Run it only to refresh the list; the result is committed, so the app never asks a server.
Names come from Razorpay's MIT-licensed IFSC data. A line is a bank's name, or "short|full" for a
bank whose messages the app knows: short is its label in data/PaymentParser.kt. Those come first.
"""
import json, os, urllib.request

SRC = "https://raw.githubusercontent.com/razorpay/ifsc/master/src/"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/res/raw/banks.txt")
KNOWN = [  # the first eight show as popular
    "SBI|State Bank of India", "HDFC Bank|HDFC Bank", "ICICI Bank|ICICI Bank", "Axis Bank|Axis Bank", "Kotak|Kotak Mahindra Bank",
    "PNB|Punjab National Bank", "Bank of Baroda|Bank of Baroda", "Union Bank|Union Bank of India", "Canara Bank|Canara Bank",
    "IDFC FIRST|IDFC FIRST Bank", "IndusInd|IndusInd Bank", "Yes Bank|Yes Bank", "Federal Bank|Federal Bank", "AU Bank|AU Small Finance Bank",
    "RBL Bank|RBL Bank", "IDBI Bank|IDBI Bank", "Indian Bank|Indian Bank", "Bank of India|Bank of India", "Central Bank|Central Bank of India",
    "Indian Overseas|Indian Overseas Bank", "Bandhan Bank|Bandhan Bank", "South Indian Bank|South Indian Bank", "Karnataka Bank|Karnataka Bank",
    "HSBC|HSBC Bank", "StanChart|Standard Chartered Bank", "Amex|American Express", "DBS|DBS Bank", "OneCard|OneCard",
]
# Names the data has in an old or odd form. None: in KNOWN already, a repeat, or closed.
FIX = {
    "IDBI": None, "Indusind Bank": None, "Hongkong & Shanghai Banking Corporation": None, "Development Bank of Singapore": None,
    "MAHESH SAHAKARI BANK LTD PUNE": None, "Paytm Payments Bank": None, "CITI Bank": "Citi Bank", "Catholic Syrian Bank": "CSB Bank",
    "TELANGANA GRAMEENA BANK": "Telangana Grameena Bank", "HASTI Co-operative Bank": "Hasti Co-operative Bank",
    "Akhand Anand Co.op Bank": "Akhand Anand Co-operative Bank", "Priyadarshani Nagari Sahakari Bank Jalna.": "Priyadarshani Nagari Sahakari Bank Jalna",
    "Shri Basaveshwar Sahakari Bank Nyt.bagalkot": "Shri Basaveshwar Sahakari Bank Bagalkot", "Sarvodaya Commerical Co-operative Bank": "Sarvodaya Commercial Co-operative Bank",
    "Vardhaman (mahila) Co-operative Urban Bank": "Vardhaman Mahila Co-operative Urban Bank",
}

def get(name): return json.load(urllib.request.urlopen(SRC + name, timeout=30))

names, banks = get("banknames.json"), get("banks.json")
full = {k.split("|")[1] for k in KNOWN}
live = {FIX.get(names[c], names[c]) for c, b in banks.items() if b.get("upi")} - {None} - full
with open(OUT, "w") as f: f.write("\n".join(KNOWN + sorted(live, key=str.lower)) + "\n")
print(len(KNOWN) + len(live), "banks")
