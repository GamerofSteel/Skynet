"""Tests für update.py, ohne Netz. Aufruf: python3 contest/test_update.py"""
import calendar
import json
import os
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import update  # noqa: E402

A, B, C = "a" * 12 + "4" + "a" * 19, "b" * 12 + "4" + "b" * 19, "c" * 12 + "4" + "c" * 19
MON = calendar.timegm((2026, 12, 28, 0, 0, 0))  # Montag, 2026-W53
# Genau so meldet es die Mod (Contest.message): 5 Sven T4, 1 Voidgloom T5
SAMPLE = "2026-W53 " + A + " Tester_1 0a1b2c3d 0,0,0,0,0,0,0,0,0,0,0,0,0,5,0,0,0,0,0,1,0,0,0,0,0,0,0,0,0,0"


def line(text, at, event="message"):
    return json.dumps({"id": "abcdefgh1234", "time": at, "event": event, "topic": "t", "message": text})


def report(week, uuid, dev, sven, name="Tester_1"):
    return "%s %s %s %s %s" % (week, uuid, name, dev, ",".join(str(sven if i == 13 else 0) for i in range(30)))


def fresh():
    return {update.week_id(s): {"week": update.week_id(s), "start": s * 1000, "players": []} for s in (MON, MON - update.WEEK)}


def run(lines, name_of=lambda u: "Tester_1"):
    w = fresh()
    update.merge(w, lines, name_of)
    return w


def sven(week, uuid=A):
    return {d: update.counters(k)[13] for p in week["players"] if p["uuid"] == uuid for d, k in p["dev"].items()}


# Wochen, auch über den Jahreswechsel
for t, want in (((2026, 12, 28, 0, 0, 0), "2026-W53"), ((2027, 1, 3, 23, 59, 59), "2026-W53"), ((2027, 1, 4, 0, 0, 0), "2027-W01"), ((2026, 12, 27, 23, 59, 59), "2026-W52")):
    assert update.week_id(update.start_of(calendar.timegm(t))) == want, (t, want)
assert update.start_of(MON) == MON and update.start_of(MON + update.WEEK - 1) == MON

# Meldung lesen
w = run([line(SAMPLE, MON + 3600)])["2026-W53"]["players"]
assert w == [{"uuid": A, "name": "Tester_1", "checked": True, "dev": {"0a1b2c3d": SAMPLE.split()[4]}}], w
assert sum(update.counters(w[0]["dev"]["0a1b2c3d"])) == 6

# Je Gerät der höchste Stand, auch wenn Meldungen vertauscht ankommen; zweites Gerät daneben
w = run([line(report("2026-W53", A, "00000001", n), MON + 9000 + i) for i, n in enumerate((3, 9, 7))] + [line(report("2026-W53", A, "00000002", 4), MON + 9999)])
assert sven(w["2026-W53"]) == {"00000001": 9, "00000002": 4}

# Falsches Format, falsche Woche, zu früh, zu spät
end = MON + update.WEEK
bad = [line(SAMPLE + " x", MON + 3600), line(SAMPLE + "\n", MON + 3600), line(SAMPLE.replace("0a1b2c3d", "0A1B2C3D"), MON + 3600), line(SAMPLE[:-2], MON + 3600),
       line(SAMPLE.replace("Tester_1", "Täster"), MON + 3600), line(SAMPLE, MON + 3600, "open"), "kaputt", "[]", "{}", '{"event":"message","time":null,"message":5}', "null",
       line(SAMPLE.replace("W53", "W40"), MON + 3600), line(SAMPLE.replace("2026-W53", "2027-W01"), MON + 3600), line(SAMPLE, MON - 1), line(SAMPLE, end + update.LATE)]
assert run(bad) == fresh()
assert sven(run([line(report("2026-W53", A, "00000001", 9), end + update.LATE - 1)])["2026-W53"]) == {"00000001": 9}
assert sven(run([line(report("2026-W52", A, "00000001", 9), MON + 60)])["2026-W52"]) == {"00000001": 9}

# Unmögliche Zahlen fallen weg, der alte Stand bleibt; auch über mehrere Geräte. 3600 s / 15 + 2 = 242
w = run([line(report("2026-W53", A, "00000001", 242), MON + 3600), line(report("2026-W53", A, "00000001", 243), MON + 3600), line(report("2026-W53", A, "00000002", 1), MON + 3600),
         line(report("2026-W53", B, "00000001", 243), MON + 3600), line(report("2026-W53", C, "00000001", 0), MON + 3600)])["2026-W53"]
assert sven(w) == {"00000001": 242} and len(w["players"]) == 1
w = run([line(report("2026-W53", A, "%08x" % i, 1), MON + 90000) for i in range(30)])["2026-W53"]
assert len(sven(w)) == update.MAX_DEVICES

# Name prüfen: gibt es nicht = raus, nicht erreichbar = erst mal übernehmen
assert run([line(SAMPLE, MON + 3600)], lambda u: "")["2026-W53"]["players"] == []
assert run([line(SAMPLE, MON + 3600)], lambda u: None)["2026-W53"]["players"][0]["checked"] is False
replies = {}
update.get = lambda url: replies[url]
replies[update.NAMES + A] = (200, json.dumps({"success": True, "data": {"player": {"username": "Echt", "raw_id": A}}}))
replies[update.NAMES + B] = (400, json.dumps({"success": False, "code": "minecraft.invalid_username", "data": {}}))
replies[update.NAMES + C] = (0, "")
assert [update.check_name(u) for u in (A, B, C)] == ["Echt", "", None]

# Ganzer Lauf: Wochenwechsel, verspätete Meldung, Nachprüfen des Namens, nur zwei Adressen
with tempfile.TemporaryDirectory() as d:
    def cycle(now, lines):
        asked = []
        box = "\n".join(lines) + "\n"

        def get(url):
            asked.append(url)
            return (200, box) if url.startswith(update.INBOX) else replies[url]
        update.get = get
        update.main(d, now)
        assert all(u == update.INBOX + "/json?poll=1&since=all" or u.startswith(update.NAMES) for u in asked), asked
        return [json.load(open(os.path.join(d, f), encoding="utf-8")) for f in ("contest.json", "contest-last.json", "week.json")], asked

    (cur, last, old), asked = cycle(MON + 90000, [line(SAMPLE, MON + 86400), line(report("2026-W53", C, "00000003", 8), MON + 86500), line(report("2026-W53", B, "00000004", 8), MON + 86500)])
    assert cur["week"] == "2026-W53" and cur["start"] == MON * 1000 and cur["updated"] == (MON + 90000) * 1000
    assert [(p["name"], p["checked"]) for p in cur["players"]] == [("Echt", True), ("Tester_1", False)], cur
    assert last["week"] == "2026-W52" and last["players"] == [] and old["players"] == [] and old["start"] == cur["start"]
    replies[update.NAMES + C] = (200, json.dumps({"success": True, "data": {"player": {"username": "Spaet", "raw_id": C}}}))
    (cur, last, old), asked = cycle(MON + 95000, [])
    assert [p["name"] for p in cur["players"]] == ["Echt", "Spaet"] and len(asked) == 2, asked
    # neue Woche: die alte wird zur letzten, eine späte Meldung zählt dort noch, Namen werden nicht nochmal geprüft
    (cur, last, old), asked = cycle(end + 7200, [line(report("2026-W53", C, "00000003", 20), end + 60), line(report("2027-W01", C, "00000003", 2), end + 3600)])
    assert cur["week"] == "2027-W01" and sven(cur, C) == {"00000003": 2} and sven(last, C) == {"00000003": 20} and len(last["players"]) == 2 and len(asked) == 1
    # Briefkasten nicht erreichbar: Stand und Zeit bleiben, die Mod holt sich dann alles seit dem letzten guten Lauf selbst
    def failed(now):
        update.get = lambda url: (429, "")
        update.main(d, now)
        return [json.load(open(os.path.join(d, f), encoding="utf-8")) for f in ("contest.json", "contest-last.json")]
    cur, last = failed(end + 9000)
    assert sven(cur, C) == {"00000003": 2} and cur["updated"] == last["updated"] == (end + 7200) * 1000, (cur["updated"], last["updated"])
    cur, last = failed(end + update.WEEK + 60)
    assert cur["week"] == "2027-W02" and cur["updated"] == 0 and sven(last, C) == {"00000003": 2} and last["updated"] == (end + 7200) * 1000
    # zwei Wochen Pause: nichts Altes bleibt stehen
    (cur, last, old), asked = cycle(end + 3 * update.WEEK, [])
    assert cur["players"] == [] and last["players"] == [] and cur["week"] == "2027-W04"

print("alle Tests ok")
