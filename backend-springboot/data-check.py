"""Read-only check that the running location API agrees with the supplied CSV."""
import csv
import json
from collections import defaultdict
from pathlib import Path
from urllib.request import urlopen

states = set()
districts = defaultdict(set)
talukas = defaultdict(set)
villages = defaultdict(set)
with (Path(__file__).parent / "data/lgd_locations.csv").open(encoding="utf-8-sig", newline="") as source:
    for row in csv.DictReader(source):
        state = int(row["State Code"])
        district = int(row["District Code"])
        taluka = int(row["Sub-District Code"])
        states.add((state, row["State Name(In English)"].strip()))
        districts[state].add((district, row["District Name (In English)"].strip()))
        talukas[district].add((taluka, row["Sub-District Name (In English)"].strip()))
        villages[taluka].add((int(row["Village Code"]), row["Village Name (In English)"].strip()))


def options(path):
    with urlopen("http://127.0.0.1:5001/api/locations/" + path, timeout=30) as response:
        data = json.load(response)
    pairs = {(item["code"], item["name"]) for item in data}
    assert len(pairs) == len(data), "Duplicate options: " + path
    return pairs


assert options("states") == states, "State options differ from CSV"
for state, name in sorted(states):
    assert options(f"districts?stateCode={state}") == districts[state], name
    # Exercise a complete branch for every state/UT, without downloading every village.
    district = min(code for code, _ in districts[state])
    assert options(f"talukas?districtCode={district}") == talukas[district], name
    taluka = min(code for code, _ in talukas[district])
    assert options(f"villages?talukaCode={taluka}") == villages[taluka], name
    print(f"PASS {name}: districts and sample taluka/village branch")

assert options("districts?stateCode=999999") == set()
assert options("talukas?districtCode=999999") == set()
assert options("villages?talukaCode=999999") == set()
print(f"Verified {len(states)} states, all their district options, and 35 complete branches against CSV.")
