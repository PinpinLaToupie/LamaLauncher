"""Writes a settings store for the emulator: folders, favorites and the options under test."""
import json, os, struct, subprocess, sys

def varint(n):
    out = b""
    while True:
        b, n = n & 127, n >> 7
        out += bytes([b | 128 if n else b])
        if not n:
            return out

def field(num, payload):
    return varint(num << 3 | 2) + varint(len(payload)) + payload

def value(v):
    if isinstance(v, bool):
        return b"\x08" + bytes([v])
    if isinstance(v, float):
        return b"\x15" + struct.pack("<f", v)
    if isinstance(v, int):
        return b"\x18" + varint(v)
    return field(5, v.encode())

def key(line):
    pkg, cls = line.strip().split("/")
    return f"{pkg}/{pkg + cls if cls.startswith('.') else cls}"

out = subprocess.run(
    ["adb", "shell", "cmd", "package", "query-activities", "--brief",
     "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER"],
    capture_output=True, text=True).stdout
apps = sorted({key(l) for l in out.splitlines() if "/" in l and "lamadigital" not in l and "binance" not in l})
print(len(apps), "apps", file=sys.stderr)
names = ("Banque Bouffe Code Crypto Film Google IA Jeux Maison Microsoft Musique Outils Photo Pokémon Pro Radio "
         "Réseaux Samsung Santé Shopping Sport Transport Vidéo Voyage").split()
folders = [{"id": f"t{i}", "name": n, "apps": [apps[(i + k) % len(apps)] for k in range(3 + i % 7)]}
           for i, n in enumerate(names)]
prefs = {
    "folders_json": json.dumps(folders), "favorites_order": "\n".join(apps[:14] + [f"folder:t{i}" for i in range(6)] + apps[14:]), "favorites_ever_set": True,
    "welcome_seen": True, "layout_defaults_version": 1, "icon_size_dp": 48, "label_size_sp": 18,
    "edge_side": "RIGHT", "az_strip_visibility": "ALWAYS", "always_show_az": True,
    "az_band_top_fraction": 0.43, "az_band_height_fraction": 0.51, "scrub_style": "RIPPLE",
    "scrub_bubble_shape": "CIRCLE", "scrub_reach_percent": 90, "section_top_percent": 40,
    "folders_in_app_list": True, "folders_at_top": True, "swipe_up_opens_search": True,
    "applist_search_enabled": True, "dim_home_alpha": 0.0, "dim_wallpaper_alpha": 0.25,
    "lama_clock_size": 150, "lama_clock_layout": "CHEVAUCHEE", "lama_clock_font": "BULLE", "lama_clock_tint": "DEUX_TONS",
    "lama_second_on": True, "lama_second_city": "Sydney", "lama_second_zone": "Australia/Sydney",
    "lama_second_latitude": -33.87, "lama_second_longitude": 151.21,
    "lama_recent_apps": "\n".join(reversed(apps[2:14])),
    "lama_habits_json": json.dumps({f"{d}{h}": {a: 5 for a in apps[3:8]} for d in "sw" for h in range(6)}),
    "lama_weather_city": "Paris", "lama_weather_latitude": 48.85, "lama_weather_longitude": 2.35,
}
if os.environ.get("SUITE"):
    prefs.update({
        "lama_wallpaper_colors": True, "lama_clock_size": 100, "lama_clock_layout": "LIGNE",
        "lama_my_widgets": json.dumps([{"id": "w1", "title": "Aujourd'hui", "forecast": True,
                                        "tasks": [{"t": "Pain", "d": False}, {"t": "Appeler Hélène", "d": True}]}]),
    })
open(sys.argv[1], "wb").write(b"".join(field(1, field(1, k.encode()) + field(2, value(v))) for k, v in prefs.items()))
