"""
Turns the open data of https://github.com/datameet/railways (CC0) into the two small files that provider-simulator reads.

usage: python build.py <folder with stations.json, trains.json and schedules.json>

Only long-distance trains are kept. A train is left out when its data cannot be right: no classes, times that run
backwards, or stations that do not lie on one line.
"""
import csv
import json
import math
import re
import sys
from collections import defaultdict
from pathlib import Path

TARGET = Path(__file__).parent.parent / "src/main/resources/timetable"
TYPES = {"Exp", "SF", "Raj", "Drnt", "SKr", "JShtb", "Shtb", "Mail", "GR", "Toy"}
CLASSES = {"first_ac": "1A", "second_ac": "2A", "third_ac": "3A", "sleeper": "SL", "chair_car": "CC",
           "first_class": "FC"}
# Shimla, Ooty and Darjeeling: slow trains that people take for the view
HILLS = {"SML", "UAM", "DJ"}
WRONG_PLACES = {"CII", "HYG"}
FASTEST_KMH = 170
LONGEST_WAIT = 300

# Names that changed since the data was collected
STATIONS = {
    "ADI": "Ahmedabad", "ALD": "Prayagraj", "BCT": "Mumbai Central", "BDTS": "Bandra Terminus (Mumbai)",
    "BSB": "Varanasi", "BZA": "Vijayawada", "CSTM": "Mumbai CSMT", "DEE": "Delhi Sarai Rohilla", "DLI": "Old Delhi",
    "ERS": "Ernakulam Junction (Kochi)", "ERN": "Ernakulam Town (Kochi)", "FD": "Ayodhya Cantt",
    "GR": "Kalaburagi", "HBJ": "Rani Kamlapati (Bhopal)", "HWH": "Howrah (Kolkata)", "JHS": "Jhansi",
    "KOAA": "Kolkata", "LTT": "Lokmanya Tilak Terminus (Mumbai)", "MAO": "Madgaon (Goa)", "MAS": "Chennai Central",
    "MGS": "Pt. Deen Dayal Upadhyaya", "MS": "Chennai Egmore", "MUV": "Banaras (Varanasi)", "MYS": "Mysuru",
    "NDLS": "New Delhi", "NJP": "New Jalpaiguri (Siliguri)", "NZM": "Hazrat Nizamuddin (Delhi)",
    "ANVT": "Anand Vihar (Delhi)", "SBC": "KSR Bengaluru", "SML": "Shimla", "UAM": "Ooty", "DJ": "Darjeeling", "SDAH": "Sealdah (Kolkata)", "SHM": "Shalimar (Kolkata)",
    "SC": "Secunderabad (Hyderabad)", "TATA": "Tatanagar (Jamshedpur)", "UBL": "Hubballi",
    "VSKP": "Visakhapatnam", "YPR": "Yesvantpur (Bengaluru)", "AWB": "Chhatrapati Sambhajinagar",
    "KCG": "Kacheguda (Hyderabad)", "HYB": "Hyderabad Deccan", "TVC": "Thiruvananthapuram Central",
}
TOWNS = {
    "Bangalore": "Bengaluru", "Mangalore": "Mangaluru", "Mysore": "Mysuru", "Allahabad": "Prayagraj",
    "Gulbarga": "Kalaburagi", "Hubli": "Hubballi", "Belgaum": "Belagavi", "Shimoga": "Shivamogga",
    "Bellary": "Ballari", "Hospet": "Hosapete", "Bijapur": "Vijayapura", "Trivandrum": "Thiruvananthapuram",
    "Trichy": "Tiruchirappalli", "Calicut": "Kozhikode", "Aurangabad": "Chhatrapati Sambhajinagar",
    "Bombay": "Mumbai", "Baroda": "Vadodara", "Habibganj": "Rani Kamlapati", "Mughalsarai": "Pt. Deen Dayal Upadhyaya",
}
WORDS = {"Exp": "Express", "Sf": "Superfast", "Spl": "Special", "Jn": "", "Junction": "", "Jn.": "", "Ltt": "LTT",
         "Csmt": "CSMT", "Cst": "CSMT", "Ac": "AC", "Ksr": "KSR", "Kol": "Kolkata", "Dn": "", "Up": "", "Salimar": "Shalimar", "Expre": "Express", "Expres": "Express", "Cant": "Cantt", "Rd": "Road", "Rivandrum": "Thiruvananthapuram",
         "Cent": "Central"}


def minutes(text):
    if text in (None, "None"):
        return None
    hours, rest, _ = text.split(":")
    return int(hours) * 60 + int(rest)


def kilometres(a, b):
    lat1, lon1, lat2, lon2 = map(math.radians, (*a, *b))
    h = math.sin((lat2 - lat1) / 2) ** 2 + math.cos(lat1) * math.cos(lat2) * math.sin((lon2 - lon1) / 2) ** 2
    return 12742 * math.asin(math.sqrt(h))


def clean(name):
    """HOWRAH - AHMEDABAD SF EXP: Howrah - Ahmedabad Superfast Express"""
    name = re.sub(r"(?<=[a-z])CST\b", " CST", name)
    words = re.sub(r"\s*-\s*", " - ", name.replace(",", " ")).split()
    words = [word if re.search("[a-z]", word) else word.capitalize() for word in words]
    words = [WORDS.get(word.capitalize(), TOWNS.get(word, word)) for word in words]
    return " ".join(word for word in words if word)


def in_order(stops, position):
    """The day is wrong for some stops, so the numbering of the source is tried too. The shorter way is right."""
    def time(stop):
        return stop["departure"] if stop["departure"] is not None else stop["arrival"]

    def length(route):
        points = [position[stop["station_code"]] for stop in route]
        return sum(map(kilometres, points, points[1:]))

    return min(sorted(stops, key=lambda stop: ((stop["day"] or 1), time(stop))),
               sorted(stops, key=lambda stop: stop["id"]), key=length)


def timetable(train, stops, position):
    """Station, arrival, departure and distance of every stop, in minutes and kilometres from the start."""
    route = in_order([stop for stop in stops if stop["station_code"] in position
                      and (stop["arrival"] is not None or stop["departure"] is not None)], position)
    result = []
    clock = travelled = wrong = 0
    last = None
    for index, stop in enumerate(route):
        arrival = stop["arrival"] if stop["arrival"] is not None else stop["departure"]
        departure = stop["departure"] if stop["departure"] is not None else arrival
        if index == 0:
            arrival = departure
            clock = departure
        else:
            step = kilometres(position[last], position[stop["station_code"]])
            arrival = clock + (arrival - clock) % 1440
            # Passing times are rounded to full minutes. One wrong station does not spoil the whole train.
            if (step > 5 and step / (arrival - clock + 2) * 60 > FASTEST_KMH
                    or arrival - clock > LONGEST_WAIT and step < 100):
                wrong += 1
                if wrong > 4:
                    return None
                continue
            travelled += step
            departure = arrival + (departure - arrival) % 1440
            clock = departure
        last = stop["station_code"]
        if index in (0, len(route) - 1) or departure > arrival:
            result.append([stop["station_code"], arrival, departure, travelled])
    if len(result) < 2 or travelled < 10:
        return None
    if train["distance"] and not 0.65 <= travelled / train["distance"] <= 1.15:
        return None
    # The straight lines between the stations are a little shorter than the railway.
    factor = train["distance"] / travelled if train["distance"] else 1.05
    speed = travelled * factor / (result[-1][1] - result[0][2]) * 60
    if not (8 if train["type"] == "Toy" else 18) <= speed <= 115:
        return None
    return [(code, arrival, departure, round(way * factor)) for code, arrival, departure, way in result]


def main(folder):
    def read(name):
        return json.loads((folder / name).read_text(encoding="utf-8"))

    stations = {place["properties"]["code"]: place for place in read("stations.json")["features"]}
    position = {code: (place["geometry"]["coordinates"][1], place["geometry"]["coordinates"][0])
                for code, place in stations.items() if place["geometry"] and code not in WRONG_PLACES}
    stops = defaultdict(list)
    for stop in read("schedules.json"):
        stop["arrival"], stop["departure"] = minutes(stop["arrival"]), minutes(stop["departure"])
        stops[stop["train_number"]].append(stop)

    trains, left_out = [], []
    for train in (place["properties"] for place in read("trains.json")["features"]):
        ends = {train["from_station_code"], train["to_station_code"]}
        if not re.fullmatch(r"\d{5}", train["number"]):
            # Coaches that belong to another train
            continue
        if ends & HILLS and train["number"][0] != "0":
            train["type"] = "Toy"
        elif train["type"] not in TYPES or train["number"][0] not in "12":
            continue
        classes = [short for name, short in CLASSES.items() if train[name]]
        if train["type"] == "Toy":
            classes = ["FC"]
            train["distance"] = None
        route = timetable(train, stops[train["number"]], position) if classes else None
        if route:
            trains.append((train["number"], clean(train["name"]), train["type"], " ".join(classes),
                           " ".join(f"{code}:{arrival}:{departure}:{way}" for code, arrival, departure, way in route)))
        else:
            left_out.append(train["number"])

    used = {part.split(":")[0] for train in trains for part in train[4].split()}
    TARGET.mkdir(parents=True, exist_ok=True)
    with open(TARGET / "stations.csv", "w", encoding="utf-8", newline="\n") as file:
        out = csv.writer(file, lineterminator="\n")
        for code in sorted(used):
            name = STATIONS.get(code) or clean(stations[code]["properties"]["name"])
            out.writerow((code, name, *(round(part, 4) for part in position[code])))
    with open(TARGET / "trains.csv", "w", encoding="utf-8", newline="\n") as file:
        csv.writer(file, lineterminator="\n").writerows(sorted(trains))
    print(f"{len(trains)} trains, {len(used)} stations, left out: {len(left_out)}")
    return left_out


if __name__ == "__main__":
    main(Path(sys.argv[1]))
