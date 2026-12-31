#!/usr/bin/env python3
"""Fills the debug app on a running emulator with demo books, so every screen has something on it.

Replaces the books it made before (their IDs start with demo-) and touches nothing else.
Usage: scripts/seed-demo.py [emulator serial]. Real phones are refused.
"""
import json, os, random, shutil, subprocess, sys
from datetime import date, datetime, timedelta

PKG = "dev.adityaongit.expenses"
SERIAL = sys.argv[1] if len(sys.argv) > 1 else "emulator-5554"
if not SERIAL.startswith("emulator-"):
    sys.exit("Only for emulators: demo data does not belong on a real phone.")
ADB = shutil.which("adb") or os.path.expanduser("~/Library/Android/sdk/platform-tools/adb")
random.seed(7)
today = date.today()
sql = ["PRAGMA foreign_keys=ON;", "BEGIN;", "DELETE FROM captures WHERE id LIKE 'demo-%';", "DELETE FROM projects WHERE id LIKE 'demo-%';",
       "DELETE FROM accounts WHERE id LIKE 'demo-%';"]
count = 0


def q(v):
    return "NULL" if v is None else str(v) if isinstance(v, (int, float)) else "'" + str(v).replace("'", "''") + "'"


def insert(table, **row):
    sql.append(f"INSERT INTO {table}({','.join(row)}) VALUES({','.join(map(q, row.values()))});")


def millis(d, t="12:00"):
    return int(datetime.fromisoformat(f"{d}T{t}").timestamp() * 1000)


def book(id, name, tint, categories, budget=0, limits=None, business="personal", days_old=90):
    at = millis(today - timedelta(days=days_old))
    insert("projects", id=f"demo-{id}", name=name, createdAt=at, updatedAt=at, businessId=business,
           settingsJson=json.dumps({"categories": categories, "tint": tint, "budget": budget * 100, "categoryBudgets": {k: v * 100 for k, v in (limits or {}).items()}}))


def party(book, id, name, phone=None):
    insert("parties", id=f"demo-{id}", projectId=f"demo-{book}", name=name, updatedAt=millis(today), phone=phone)


def account(id, name, mode, rupees):
    """An account and what is in it now."""
    now = millis(today, datetime.now().strftime("%H:%M"))
    sql.append(f"DELETE FROM accounts WHERE name={q(name)};")
    insert("accounts", id=f"demo-{id}", name=name, mode=mode, createdAt=now, balance=round(rupees * 100), balanceAt=now)


def entry(book, ago, kind, item, rupees, note="", mode=None, account=None, time=None, party=None, message=None, who="", split=None):
    """[message] is the bank SMS an auto-logged entry came from."""
    global count
    count += 1
    d = today - timedelta(days=ago)
    t = time or f"{random.randint(9, 21):02d}:{random.randint(0, 59):02d}"
    if ago == 0:
        t = min(t, datetime.now().strftime("%H:%M"))
    id = f"demo-e{count}"
    insert("entries", id=id, projectId=f"demo-{book}", date=str(d), kind=kind, partyId=party and f"demo-{party}", item=item, qty=0, rate=0,
           amount=round(rupees * 100), note=note, createdAt=millis(d, t), updatedAt=millis(d, t), mode=mode, time=t, account=account, splitId=split)
    if message:
        source, text, ref = message
        sender = {"HDFC Bank": "VM-HDFCBK-S", "ICICI Bank": "VM-ICICIB-S", "SBI": "VM-SBIUPI-S"}[source]
        insert("captures", id=f"demo-c{count}", at=millis(d, t), source=source, text=text, kind=kind, amount=round(rupees * 100), who=who,
               account=account, ref=ref, note=note, entryId=id, sender=sender)


HDFC, ICICI, SBI = "HDFC Bank ··1234", "ICICI Bank Credit Card ··7001", "SBI ··4321"


def upi(ago, who, item, rupees, account=HDFC, time=None):
    ref = str(random.randint(630000000000, 639999999999))
    bank = "HDFC Bank" if account == HDFC else "SBI"
    d = (today - timedelta(days=ago)).strftime("%d/%m/%y")
    entry("me", ago, "OUT", item, rupees, f"Paid to {who}\nUPI Ref {ref}", "UPI", account, time, who=who,
          message=(bank, f"Sent Rs.{rupees:.2f} From {bank} A/C *{account[-4:]} To {who.upper()} On {d} Ref {ref} Not You? Call 18005550000", ref))


def card(ago, who, item, rupees, time=None):
    d = (today - timedelta(days=ago)).strftime("%d-%b-%y")
    entry("me", ago, "OUT", item, rupees, f"Paid to {who}", "CARD", ICICI, time, who=who,
          message=("ICICI Bank", f"INR {rupees:.2f} spent using ICICI Bank Card XX7001 on {d} on {who.upper()}. Avl Limit: INR 1,20,000.00.", None))


# Everyday money, mostly logged from notifications.
book("me", "Everyday", 0, ["Food", "Groceries", "Transport", "Tea & snacks", "Shopping", "Bills", "Rent", "Subscriptions", "Health", "Fuel", "Salary"], budget=250000)
for month in range(4):
    back = lambda day: (today - (today.replace(day=1) - timedelta(days=30 * month)).replace(day=day)).days
    if back(1) >= 0:
        entry("me", back(1), "IN", "Salary", 92000, "Received from Acme Technologies\nRef NEFT2610" + str(4400 + month), "BANK", HDFC, "09:12", who="Acme Technologies",
              message=("HDFC Bank", f"Rs.92,000.00 credited to HDFC Bank A/c XX1234 from ACME TECHNOLOGIES NEFT2610{4400 + month}", f"NEFT2610{4400 + month}"))
        entry("me", back(3), "OUT", "Rent", 24000, "December rent" if month == 0 else "Flat rent", "BANK", HDFC, "10:30")
        card(back(5), "Netflix", "Subscriptions", 649, "08:00")
        upi(back(8), "Airtel", "Bills", 1179)
shops = [("Swiggy", "Food", 180, 620), ("Zomato", "Food", 220, 740), ("Blinkit", "Groceries", 150, 980), ("Zepto", "Groceries", 90, 560), ("Uber", "Transport", 95, 410),
         ("Namma Metro", "Transport", 30, 60), ("Third Wave Coffee", "Tea & snacks", 190, 420), ("Sharma Tea Stall", "Tea & snacks", 15, 60), ("Indian Oil", "Fuel", 500, 1500), ("Apollo Pharmacy", "Health", 120, 860)]
for ago in range(1, 88):
    for who, item, low, high in random.sample(shops, random.choice([0, 1, 1, 2, 3])):
        upi(ago, who, item, random.randint(low, high), HDFC if random.random() < 0.75 else SBI)
    if ago % 9 == 4:
        card(ago, *random.choice([("Amazon", "Shopping"), ("Myntra", "Shopping"), ("BookMyShow", "Fun")]), random.randint(450, 3900))
upi(0, "Sharma Tea Stall", "Tea & snacks", 40, time="09:20")
upi(0, "Uber", "Transport", 236, time="09:55")
card(0, "Blinkit", "Groceries", 742.5, "11:05")
entry("me", 1, "OUT", "Food", 450, "Lunch with the team", "CASH", time="13:40")

# Friends who owe their part of a dinner, and one who took a loan.
party("me", "ravi", "Ravi Menon", "98765 43210")
party("me", "neha", "Neha Kapoor")
for share, who in [(850, None), (850, "ravi"), (850, "neha")]:
    entry("me", 1, "OUT", "" if who else "Food", share, "Dinner at Toit", "UPI", HDFC, "21:15", party=who, split="demo-dinner")
entry("me", 6, "LENT", "", 5000, "Till payday", party="ravi")

account("hdfc", HDFC, "BANK", 84250)
account("sbi", SBI, "BANK", 31400)
account("icici", ICICI, "CARD", -18760)
account("cash", "Cash", "CASH", 2350)

# A renovation: credit from shops, a budget with limits.
book("home", "Home renovation", 2, ["Material", "Labour", "Electrical", "Plumbing", "Paint", "Tiles"], 800000, {"Material": 250000, "Labour": 220000, "Electrical": 60000, "Paint": 40000}, days_old=70)
for id, name in [("cement", "Gupta Cement Store"), ("thekedar", "Ramesh Thekedar"), ("tiles", "Kajaria Tiles Hub"), ("electric", "Sunil Electricals")]:
    party("home", id, name)
entry("home", 66, "IN", "Advance", 500000, "From savings", "BANK", SBI)
entry("home", 60, "CREDIT", "Material", 86000, "200 bags cement", party="cement")
entry("home", 52, "OUT", "", 60000, "Part payment", "UPI", HDFC, party="cement")
entry("home", 48, "CREDIT", "Labour", 74000, "Two rooms, plaster", party="thekedar")
entry("home", 40, "OUT", "", 74000, "Settled October", "CASH", party="thekedar")
entry("home", 33, "CREDIT", "Tiles", 112000, "Hall and kitchen, 640 sq ft", party="tiles")
entry("home", 30, "OUT", "", 50000, "Advance on tiles", "BANK", SBI, party="tiles")
entry("home", 24, "OUT", "Electrical", 38500, "Wiring and switches", "UPI", HDFC, party="electric")
entry("home", 20, "OUT", "Plumbing", 27400, "Two bathrooms", "UPI", SBI)
entry("home", 12, "CREDIT", "Labour", 58000, "Tiling work", party="thekedar")
entry("home", 9, "OUT", "Paint", 44200, "Primer, putty and 60 L paint", "CARD", ICICI)
entry("home", 5, "OUT", "", 25000, "", "CASH", party="thekedar")
entry("home", 2, "CREDIT", "Material", 18400, "40 bags cement, sand", party="cement")
entry("home", 1, "OUT", "Labour", 3200, "Two helpers, one day", "CASH")

book("wedding", "Riya's wedding", 3, ["Venue", "Catering", "Decor", "Clothes", "Jewellery", "Photography"], 1500000, days_old=50)
for id, name in [("caterer", "Annapurna Caterers"), ("tent", "Shree Tent House")]:
    party("wedding", id, name)
entry("wedding", 45, "IN", "Gift", 900000, "From family", "BANK", SBI)
entry("wedding", 42, "OUT", "Venue", 250000, "Booking, half", "BANK", SBI)
entry("wedding", 28, "OUT", "Jewellery", 186000, "Ring and set", "CARD", ICICI)
entry("wedding", 21, "OUT", "Clothes", 94500, "Lehenga and sherwani", "UPI", HDFC)
entry("wedding", 14, "OUT", "Catering", 100000, "Advance, 400 plates", "UPI", HDFC, party="caterer")
entry("wedding", 7, "CREDIT", "Decor", 145000, "Stage, flowers and lights", party="tent")

book("goa", "Goa trip", 1, ["Travel", "Food", "Fuel", "Fun"], 45000, days_old=24)
entry("goa", 20, "IN", "Advance", 24000, "Pooled by four friends", "UPI", HDFC)
entry("goa", 19, "OUT", "Travel", 14800, "Flights", "CARD", ICICI)
entry("goa", 17, "OUT", "Food", 3850, "Beach shack dinner", "UPI", HDFC)
entry("goa", 16, "OUT", "Fuel", 900, "Two scooters", "CASH")
entry("goa", 16, "OUT", "Fun", 5200, "Scuba", "UPI", SBI)

sql.append(f"INSERT OR REPLACE INTO businesses(id,name,createdAt) VALUES('demo-shop','Chai shop',{millis(today)});")
book("shop", "Daily counter", 4, ["Sales", "Milk", "Snacks", "Gas", "Wages"], business="demo-shop", days_old=30)
for ago in range(0, 14):
    entry("shop", ago, "IN", "Sales", random.randint(2800, 5600), "", random.choice(["CASH", "UPI"]))
    entry("shop", ago, "OUT", "Milk", random.randint(700, 1100), "", "CASH")

sql.append("COMMIT;")
subprocess.run([ADB, "-s", SERIAL, "shell", "am", "force-stop", PKG], check=True)
subprocess.run([ADB, "-s", SERIAL, "shell", "run-as", PKG, "sqlite3", "-bail", "databases/expenses.db"], input="\n".join(sql), text=True, check=True)
subprocess.run([ADB, "-s", SERIAL, "shell", "am", "start", "-n", f"{PKG}/.MainActivity"], check=True, stdout=subprocess.DEVNULL)
print(f"Seeded {count} entries on {SERIAL}")
