"""Weekly Slayer Contest: liest contest/players.json, holt Boss-Kills je Tier (sky.coflnet.com, ohne Key)
und schreibt week.json / last.json in den Daten-Ordner (Branch contest-data).

Woche: Montag 00:00 UTC. Punkte je Slayer: Tier 1 = 1 … Tier 5 = 5 pro Boss seit Wochenstart.
Wer mitten in der Woche dazukommt, startet ab seinem ersten Abruf. Sinken Kills (Profilwechsel),
wird der Startwert neu gesetzt."""
import datetime, json, os, re, sys, time, urllib.parse, urllib.request

SLAYERS = ["zombie", "spider", "wolf", "enderman", "blaze", "vampire"]
UA = {"User-Agent": "SkyNet-Contest/1.0"}


def get(url):
    for attempt in range(3):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=30) as r:
                return json.load(r)
        except urllib.error.HTTPError as e:
            if e.code == 404:
                return None
            time.sleep(10 * (attempt + 1))
        except Exception:
            time.sleep(10 * (attempt + 1))
    return None


def week_start(now):
    d = now - datetime.timedelta(days=now.weekday())
    return d.replace(hour=0, minute=0, second=0, microsecond=0)


def kills(member):
    sb = ((member or {}).get("slayer") or {}).get("slayer_bosses") or {}
    out = {}
    for s in SLAYERS:
        b = sb.get(s) or {}
        out[s] = [int(b.get("boss_kills_tier_%d" % t, 0) or 0) for t in range(5)]
    return out


def points(base, cur):
    return {s: sum((1 << t) * max(0, cur[s][t] - base[s][t]) for t in range(5)) for s in SLAYERS}


INBOX = "https://ntfy.sh/skynet-slayer-contest-7f3a9c2e"
UUID_RE = re.compile(r"^[0-9a-f]{32}$")
NAME_RE = re.compile(r"^[A-Za-z0-9_]{2,16}$")


INB = {}


def decode(s):
    """\"z0,z1,..;s0,..\" (Reihenfolge SLAYERS) -> {slayer: [5 Tiers]} oder None."""
    try:
        parts = s.split(";")
        if len(parts) != len(SLAYERS):
            return None
        return {SLAYERS[i]: [int(x) for x in parts[i].split(",")][:5] for i in range(len(SLAYERS))}
    except Exception:
        return None


def clamp(base, cur, since_s):
    """Höchstens 1 Boss pro 15 s seit der Anmeldung (+2): zu kleiner Startwert wird angehoben."""
    lim = max(0, int(since_s)) // 15 + 2
    return {s: [max(base[s][t], cur[s][t] - lim) if cur[s][t] - base[s][t] > lim else min(base[s][t], cur[s][t]) for t in range(5)] for s in SLAYERS}


def inbox():
    """Anmeldungen der Mod (\"<uuid> <name>\") der letzten 13 h aus dem ntfy-Briefkasten."""
    out = {}
    try:
        req = urllib.request.Request(INBOX + "/json?poll=1&since=13h", headers=UA)
        with urllib.request.urlopen(req, timeout=30) as r:
            for line in r.read().decode("utf-8", "replace").splitlines():
                try:
                    ev = json.loads(line)
                except Exception:
                    continue
                if ev.get("event") != "message":
                    continue
                parts = str(ev.get("message", "")).strip().split()
                if len(parts) >= 2 and UUID_RE.match(parts[0].lower()) and NAME_RE.match(parts[1]):
                    out[parts[0].lower()] = (parts[1], decode(parts[2]) if len(parts) >= 3 else None, int(ev.get("time", 0)))
    except Exception as e:
        print("inbox error", e)
    return out


def registry(players_file, data_dir):
    """Alle Teilnehmer (uuid -> Name): gespeicherte Liste + neue Anmeldungen + Namen aus players.json.
    Neue Einträge werden über playerdb geprüft (UUID muss existieren, Name wird korrigiert)."""
    path = os.path.join(data_dir, "registry.json")
    reg = json.load(open(path, encoding="utf-8")) if os.path.exists(path) else {}
    new = 0
    for uuid, (name, _snap, _t) in INB.items():
        if uuid in reg or new >= 200:
            continue
        pl = get("https://playerdb.co/api/player/minecraft/" + uuid)
        try:
            if pl["data"]["player"]["raw_id"].lower() == uuid:
                reg[uuid] = pl["data"]["player"]["username"]
                new += 1
        except Exception:
            print("rejected", uuid, name)
    names = {n.lower() for n in reg.values()}
    for name in json.load(open(players_file, encoding="utf-8")).get("players", []):
        name = (name or "").strip()
        if not name or name.lower() in names:
            continue
        pl = get("https://playerdb.co/api/player/minecraft/" + urllib.parse.quote(name))
        try:
            reg[pl["data"]["player"]["raw_id"].lower()] = pl["data"]["player"]["username"]
            new += 1
        except Exception:
            print("unknown player", name)
    json.dump(reg, open(path, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print("registry", len(reg), "new", new)
    return reg


def main(players_file, data_dir):
    now = datetime.datetime.now(datetime.timezone.utc)
    start = week_start(now)
    wid = "%d-W%02d" % start.isocalendar()[:2]
    path = os.path.join(data_dir, "week.json")
    state = json.load(open(path, encoding="utf-8")) if os.path.exists(path) else None
    if state is None or state.get("week") != wid:
        if state is not None:
            state["final"] = True
            json.dump(state, open(os.path.join(data_dir, "last.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
        prev = {p["uuid"]: p for p in (state or {}).get("players", [])}
        state = {"week": wid, "start": int(start.timestamp() * 1000), "players": []}
        # neuer Startwert = letzter bekannter Stand (so zählt nichts doppelt)
        for u, p in prev.items():
            state["players"].append({"uuid": u, "name": p["name"], "base": p["cur"], "cur": p["cur"], "joined": state["start"]})
    known = {p["uuid"]: p for p in state["players"]}
    global INB
    INB = inbox()
    reg = registry(players_file, data_dir)
    for uuid, name in sorted(reg.items(), key=lambda x: x[1].lower()):
        fresh = (now - datetime.timedelta(minutes=3)).strftime("%Y-%m-%dT%H:%M:%SZ")
        member = get("https://sky.coflnet.com/api/profile/%s/auto?maxAge=%s" % (uuid, fresh))  # frisch, sonst alter Cache-Stand
        time.sleep(2)
        if member is None:
            print("no profile", name)
            continue
        cur = kills(member)
        p = known.get(uuid)
        if p is None:
            base = cur
            sig = INB.get(uuid)
            if sig and sig[1] and sig[2] * 1000 >= state["start"]:
                base = clamp(sig[1], cur, now.timestamp() - sig[2])  # Startstand aus der Anmeldung
            p = {"uuid": uuid, "name": name, "base": base, "cur": cur, "joined": int(now.timestamp() * 1000)}
            state["players"].append(p)
            known[uuid] = p
        p["name"] = name
        if any(cur[s][t] < p["base"][s][t] for s in SLAYERS for t in range(5)):
            p["base"] = cur  # Profil gewechselt: ab jetzt neu zählen
            p["reset"] = True
        p["cur"] = cur
    state["players"] = [p for p in state["players"] if p["uuid"] in reg]
    for p in state["players"]:
        p["points"] = points(p["base"], p["cur"])
    state["updated"] = int(now.timestamp() * 1000)
    json.dump(state, open(path, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print("week", wid, "players", len(state["players"]))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
