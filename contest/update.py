"""Weekly Slayer Contest: liest contest/players.json, holt Boss-Kills je Tier (sky.coflnet.com, ohne Key)
und schreibt week.json / last.json in den Daten-Ordner (Branch contest-data).

Woche: Montag 00:00 UTC. Punkte je Slayer: Tier 1 = 1 … Tier 5 = 5 pro Boss seit Wochenstart.
Wer mitten in der Woche dazukommt, startet ab seinem ersten Abruf. Sinken Kills (Profilwechsel),
wird der Startwert neu gesetzt."""
import datetime, json, os, sys, time, urllib.parse, urllib.request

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
    return {s: sum((t + 1) * max(0, cur[s][t] - base[s][t]) for t in range(5)) for s in SLAYERS}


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
    names = [n.strip() for n in json.load(open(players_file, encoding="utf-8")).get("players", []) if n and n.strip()]
    wanted = set()
    for name in names:
        pl = get("https://playerdb.co/api/player/minecraft/" + urllib.parse.quote(name))
        try:
            uuid = pl["data"]["player"]["raw_id"]
            name = pl["data"]["player"]["username"]
        except Exception:
            print("unknown player", name)
            continue
        wanted.add(uuid)
        member = get("https://sky.coflnet.com/api/profile/%s/auto" % uuid)
        time.sleep(2)
        if member is None:
            print("no profile", name)
            continue
        cur = kills(member)
        p = known.get(uuid)
        if p is None:
            p = {"uuid": uuid, "name": name, "base": cur, "cur": cur, "joined": int(now.timestamp() * 1000)}
            state["players"].append(p)
            known[uuid] = p
        p["name"] = name
        if any(cur[s][t] < p["base"][s][t] for s in SLAYERS for t in range(5)):
            p["base"] = cur  # Profil gewechselt: ab jetzt neu zählen
            p["reset"] = True
        p["cur"] = cur
    state["players"] = [p for p in state["players"] if p["uuid"] in wanted]
    for p in state["players"]:
        p["points"] = points(p["base"], p["cur"])
    state["updated"] = int(now.timestamp() * 1000)
    json.dump(state, open(path, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print("week", wid, "players", len(state["players"]))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
