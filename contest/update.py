"""Weekly Slayer Contest: sammelt die Boss-Zähler, die SkyNet über ntfy.sh meldet, in contest.json (diese Woche)
und contest-last.json (letzte Woche) im Branch contest-data. Es werden keine Spielerprofile abgefragt.

Woche: ab Montag 00:00 UTC. Meldung: "<Woche> <UUID> <Name> <Gerät> <30 Zähler>" (je Slayer T1 bis T5, Reihenfolge wie
Contest.TYPES in der Mod), immer der Gesamtstand der Woche. Je Gerät zählt der höchste Stand. Zusammenzählen und Punkte: Mod."""
import datetime
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request

INBOX = "https://ntfy.sh/skynet-contest-c2c0587ae3"
NAMES = "https://playerdb.co/api/player/minecraft/"
REPORT = re.compile(r"(\d{4}-W\d{2}) ([0-9a-f]{32}) ([A-Za-z0-9_]{1,16}) ([0-9a-f]{8}) (\d{1,5}(?:,\d{1,5}){29})", re.ASCII)
WEEK = 7 * 86400
LATE = 2 * 86400  # so lange nach Wochenende zählen Meldungen noch (auch in Contest.java)
FASTEST = 15  # höchstens 1 Boss je 15 s seit Wochenstart, alles darüber ist erfunden (auch in Contest.java)
MAX_PLAYERS = 500
MAX_DEVICES = 10


def get(url):
    """(Status, Text), Status 0 = nicht erreichbar."""
    status = 0
    for pause in (15, 45, 0):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "SkyNet-Contest/2.0"}), timeout=30) as r:
                return r.status, r.read(20 << 20).decode("utf-8", "replace")
        except urllib.error.HTTPError as e:
            status = e.code
            if 400 <= status < 500 and status != 429:
                return status, e.read(1 << 20).decode("utf-8", "replace")
        except Exception as e:
            status = 0
            print("nicht erreichbar:", type(e).__name__)
        time.sleep(pause)
    return status, ""


def start_of(t):
    """Montag 00:00 UTC der Woche, in der t liegt (Unix-Sekunden, der 1.1.1970 war ein Donnerstag)."""
    return (int(t) + 3 * 86400) // WEEK * WEEK - 3 * 86400


def week_id(start):
    return "%d-W%02d" % datetime.datetime.fromtimestamp(start, datetime.timezone.utc).isocalendar()[:2]


def check_name(uuid):
    """Richtiger Name zu einer UUID, "" = gibt es nicht, None = gerade nicht prüfbar."""
    status, text = get(NAMES + uuid)
    try:
        o = json.loads(text)
        if status == 200 and o["data"]["player"]["raw_id"].lower() == uuid:
            return o["data"]["player"]["username"]
        return "" if o.get("success") is False and status in (400, 404) else None
    except (ValueError, KeyError, TypeError, AttributeError):
        return None


def counters(text):
    return [int(x) for x in text.split(",")]


def merge(weeks, lines, name_of):
    """Meldungen (JSON-Zeilen von ntfy.sh) einarbeiten. Dort kann jeder schreiben, deshalb zählt nur das genaue Format."""
    for line in lines:
        try:
            ev = json.loads(line)
            m = REPORT.fullmatch(ev["message"]) if ev["event"] == "message" else None
            at = int(ev["time"])
        except (ValueError, KeyError, TypeError):
            continue
        week = weeks.get(m[1]) if m else None
        since = at - week["start"] // 1000 if week else -1
        if not 0 <= since < WEEK + LATE:
            continue
        uuid, name, dev, new = m[2], m[3], m[4], counters(m[5])
        p = next((p for p in week["players"] if p["uuid"] == uuid), None)
        devs = dict(p["dev"]) if p else {}
        if dev in devs:
            new = [max(a, b) for a, b in zip(new, counters(devs[dev]))]
        devs[dev] = ",".join(map(str, new))
        total = sum(sum(counters(d)) for d in devs.values())
        if total == 0 or total > min(since, WEEK) // FASTEST + 2 or len(devs) > MAX_DEVICES:
            print("verworfen:", uuid, dev, total)
            continue
        if p is None:
            if len(week["players"]) >= MAX_PLAYERS:
                continue
            real = name_of(uuid)
            if real == "":
                print("unbekannter Spieler:", uuid)
                continue
            p = {"uuid": uuid, "name": real or name, "checked": real is not None, "dev": {}}
            week["players"].append(p)
        p["dev"] = devs


def load(path):
    if not os.path.exists(path):
        return None
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def save(path, data):
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=1)


def main(folder, now):
    files = [os.path.join(folder, "contest.json"), os.path.join(folder, "contest-last.json")]
    starts = [start_of(now), start_of(now) - WEEK]
    weeks = {week_id(s): {"week": week_id(s), "start": s * 1000, "players": []} for s in starts}
    for old in filter(None, map(load, files)):
        if old["week"] in weeks:
            weeks[old["week"]] = old

    names = {p["uuid"]: p["name"] for w in weeks.values() for p in w["players"] if p["checked"]}

    def name_of(uuid):
        if uuid not in names:
            real = check_name(uuid)
            if real is None:
                return None
            names[uuid] = real
        return names[uuid]

    for w in weeks.values():  # beim letzten Mal nicht prüfbar
        for p in [p for p in w["players"] if not p["checked"]]:
            real = name_of(p["uuid"])
            if real == "":
                w["players"].remove(p)
            elif real:
                p.update(name=real, checked=True)

    status, text = get(INBOX + "/json?poll=1&since=all")
    if status == 200:
        merge(weeks, text.splitlines(), name_of)
    else:
        print("::warning::Briefkasten nicht lesbar, Status", status)

    for path, w in zip(files, weeks.values()):
        if status == 200:  # sonst würde die Mod alle Meldungen überspringen, die hier noch fehlen
            w["updated"] = int(now) * 1000
        w.setdefault("updated", 0)
        save(path, w)
        print(w["week"], "Spieler:", len(w["players"]))
    # SkyNet bis 5.0.218 liest week.json und fragt zu jedem Spieler darin das Profil ab: deshalb leer, der Hinweis steht im Fenster
    cur = weeks[week_id(starts[0])]
    save(os.path.join(folder, "week.json"), {"week": cur["week"] + " · please update SkyNet", "start": cur["start"], "players": [], "updated": cur["updated"]})


if __name__ == "__main__":
    main(sys.argv[1], time.time())
