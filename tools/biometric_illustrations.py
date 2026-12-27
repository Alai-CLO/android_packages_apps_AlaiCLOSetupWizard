#!/usr/bin/env python3
# SPDX-FileCopyrightText: The Lunaris CLO Project
# SPDX-License-Identifier: Apache-2.0

"""Generates crisp 60fps Lottie animations for Fingerprint Unlock and Face Unlock."""
import json
import math
import sys

OUT = sys.argv[1]
ACCENT = [0.91, 0.45, 0.2, 1]  # Replaced at runtime by Illustrations.java with colorAccent
INK = [0.1, 0.1, 0.1, 1]       # Replaced at runtime by Illustrations.java with textColorPrimary


def ease_kf(t1, v1, t2, v2):
    return [
        {
            "t": t1,
            "s": v1 if isinstance(v1, list) else [v1],
            "i": {"x": [0.22], "y": [1.0]},
            "o": {"x": [0.4], "y": [0.0]},
        },
        {
            "t": t2,
            "s": v2 if isinstance(v2, list) else [v2],
        },
    ]


def arc_path(cx, cy, rx, ry, a0_deg, a1_deg, steps=18):
    """Build an open smooth polyline/bezier curve along an elliptical arc."""
    v, i_t, o_t = [], [], []
    a0 = math.radians(a0_deg)
    a1 = math.radians(a1_deg)
    da = (a1 - a0) / steps
    for k in range(steps + 1):
        a = a0 + k * da
        x = cx + rx * math.cos(a)
        y = cy + ry * math.sin(a)
        # Tangent handle length for circular/elliptical arc approximation
        t = (4.0 / 3.0) * math.tan(da / 4.0)
        tx = -rx * math.sin(a) * t
        ty = ry * math.cos(a) * t
        v.append([round(x, 2), round(y, 2)])
        i_t.append([0, 0] if k == 0 else [round(-tx, 2), round(-ty, 2)])
        o_t.append([0, 0] if k == steps else [round(tx, 2), round(ty, 2)])
    return {"c": False, "v": v, "i": i_t, "o": o_t}


def make_fingerprint_lottie():
    cx, cy = 200.0, 206.0
    shapes = []

    # Soft breathing outer pulse ring
    shapes.append({
        "ty": "gr",
        "nm": "pulse_ring",
        "it": [
            {"ty": "el", "nm": "el", "p": {"a": 0, "k": [cx, 200.0]}, "s": {"a": 0, "k": [276, 276]}},
            {
                "ty": "st", "nm": "st",
                "c": {"a": 0, "k": ACCENT},
                "o": {
                    "a": 1,
                    "k": [
                        {"t": 0, "s": [0], "i": {"x": [0.22], "y": [1]}, "o": {"x": [0.4], "y": [0]}},
                        {"t": 48, "s": [32], "i": {"x": [0.22], "y": [1]}, "o": {"x": [0.4], "y": [0]}},
                        {"t": 118, "s": [0]},
                    ],
                },
                "w": {"a": 0, "k": 4.5},
                "lc": 2, "lj": 2,
            },
            {
                "ty": "tr",
                "p": {"a": 0, "k": [cx, 200.0]}, "a": {"a": 0, "k": [cx, 200.0]},
                "s": {"a": 1, "k": ease_kf(0, [86, 86], 118, [110, 110])},
                "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100},
            },
        ],
    })

    # Clean base circle outline
    shapes.append({
        "ty": "gr",
        "nm": "base_ring",
        "it": [
            {"ty": "el", "nm": "el", "p": {"a": 0, "k": [cx, 200.0]}, "s": {"a": 0, "k": [248, 248]}},
            {"ty": "st", "nm": "st", "c": {"a": 0, "k": INK}, "o": {"a": 0, "k": 12}, "w": {"a": 0, "k": 3.5}, "lc": 2, "lj": 2},
            {"ty": "tr", "p": {"a": 0, "k": [0, 0]}, "a": {"a": 0, "k": [0, 0]}, "s": {"a": 0, "k": [100, 100]}, "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100}},
        ],
    })

    # Perfectly symmetric nested fingerprint arches centered on x=200
    def arch(name, rx, ry, a0, a1, t0, t1, col, w=9.5, y_off=0.0):
        shapes.append({
            "ty": "gr",
            "nm": name,
            "it": [
                {"ty": "sh", "nm": "p", "ks": {"a": 0, "k": arc_path(cx, cy + y_off, rx, ry, a0, a1, steps=22)}},
                {"ty": "st", "nm": "st", "c": {"a": 0, "k": col}, "o": {"a": 0, "k": 94}, "w": {"a": 0, "k": w}, "lc": 2, "lj": 2},
                {"ty": "tm", "nm": "tm", "s": {"a": 0, "k": 0}, "e": {"a": 1, "k": ease_kf(t0, 0, t1, 100)}, "o": {"a": 0, "k": 0}},
                {"ty": "tr", "p": {"a": 0, "k": [0, 0]}, "a": {"a": 0, "k": [0, 0]}, "s": {"a": 0, "k": [100, 100]}, "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100}},
            ],
        })

    # Center vertical core line
    shapes.append({
        "ty": "gr",
        "nm": "core_stem",
        "it": [
            {"ty": "sh", "nm": "p", "ks": {"a": 0, "k": {"c": False, "v": [[cx, cy + 46], [cx, cy - 8]], "i": [[0, 0], [0, 0]], "o": [[0, 0], [0, 0]]}}},
            {"ty": "st", "nm": "st", "c": {"a": 0, "k": ACCENT}, "o": {"a": 0, "k": 96}, "w": {"a": 0, "k": 9.5}, "lc": 2, "lj": 2},
            {"ty": "tm", "nm": "tm", "s": {"a": 0, "k": 0}, "e": {"a": 1, "k": ease_kf(4, 0, 28, 100)}, "o": {"a": 0, "k": 0}},
            {"ty": "tr", "p": {"a": 0, "k": [0, 0]}, "a": {"a": 0, "k": [0, 0]}, "s": {"a": 0, "k": [100, 100]}, "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100}},
        ],
    })

    # Symmetric arches radiating outward (angles centered around -90 deg = straight up)
    arch("arch_1", 21, 31, -222, 42, 10, 40, ACCENT, y_off=-4)
    arch("arch_2", 42, 54, -224, 44, 18, 52, INK, y_off=-2)
    arch("arch_3", 63, 76, -214, 34, 26, 62, INK, y_off=-1)
    # Outer upper brow arc (symmetric left/right)
    arch("arch_4_top", 84, 96, -158, -22, 34, 72, ACCENT, y_off=0)
    # Symmetric lower left & right side curves
    arch("arch_4_l", 84, 96, 150, 188, 38, 76, INK, y_off=0)
    arch("arch_4_r", 84, 96, -8, 30, 38, 76, INK, y_off=0)

    return {
        "v": "5.7.4", "fr": 60, "ip": 0, "op": 120, "w": 400, "h": 400,
        "nm": "fingerprint_unlock", "ddd": 0, "assets": [],
        "layers": [{
            "ddd": 0, "ind": 1, "ty": 4, "nm": "fingerprint", "sr": 1,
            "ks": {
                "o": {"a": 0, "k": 100}, "r": {"a": 0, "k": 0},
                "p": {"a": 0, "k": [200, 200, 0]}, "a": {"a": 0, "k": [200, 200, 0]},
                "s": {"a": 0, "k": [100, 100, 100]},
            },
            "ao": 0, "shapes": shapes, "ip": 0, "op": 120, "st": 0, "bm": 0,
        }],
    }


def make_face_lottie():
    cx, cy = 200.0, 200.0

    def bracket(name, pts):
        return {
            "ty": "gr",
            "nm": name,
            "it": [
                {"ty": "sh", "nm": "p", "ks": {"a": 0, "k": {"c": False, "v": pts, "i": [[0, 0]] * len(pts), "o": [[0, 0]] * len(pts)}}},
                {"ty": "st", "nm": "st", "c": {"a": 0, "k": INK}, "o": {"a": 0, "k": 90}, "w": {"a": 0, "k": 11}, "lc": 2, "lj": 2},
                {"ty": "tr", "p": {"a": 0, "k": [0, 0]}, "a": {"a": 0, "k": [0, 0]}, "s": {"a": 0, "k": [100, 100]}, "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100}},
            ],
        }

    # 4 corner framing brackets
    d = 108
    L = 42
    shapes = [
        bracket("tl", [[cx - d, cy - d + L], [cx - d, cy - d], [cx - d + L, cy - d]]),
        bracket("tr", [[cx + d - L, cy - d], [cx + d, cy - d], [cx + d, cy - d + L]]),
        bracket("br", [[cx + d, cy + d - L], [cx + d, cy + d], [cx + d - L, cy + d]]),
        bracket("bl", [[cx - d + L, cy + d], [cx - d, cy + d], [cx - d, cy + d - L]]),
        # Eyes
        {
            "ty": "gr", "nm": "eye_l",
            "it": [
                {"ty": "el", "nm": "el", "p": {"a": 0, "k": [cx - 38, cy - 22]}, "s": {"a": 0, "k": [18, 22]}},
                {"ty": "fl", "nm": "fl", "c": {"a": 0, "k": INK}, "o": {"a": 0, "k": 90}, "r": 1},
                {"ty": "tr", "p": {"a": 0, "k": [0, 0]}, "a": {"a": 0, "k": [0, 0]}, "s": {"a": 0, "k": [100, 100]}, "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100}},
            ],
        },
        {
            "ty": "gr", "nm": "eye_r",
            "it": [
                {"ty": "el", "nm": "el", "p": {"a": 0, "k": [cx + 38, cy - 22]}, "s": {"a": 0, "k": [18, 22]}},
                {"ty": "fl", "nm": "fl", "c": {"a": 0, "k": INK}, "o": {"a": 0, "k": 90}, "r": 1},
                {"ty": "tr", "p": {"a": 0, "k": [0, 0]}, "a": {"a": 0, "k": [0, 0]}, "s": {"a": 0, "k": [100, 100]}, "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100}},
            ],
        },
        # Minimal nose bridge
        {
            "ty": "gr", "nm": "nose",
            "it": [
                {"ty": "sh", "nm": "p", "ks": {"a": 0, "k": {"c": False, "v": [[cx, cy - 24], [cx, cy + 14], [cx - 10, cy + 14]], "i": [[0, 0], [0, 0], [0, 0]], "o": [[0, 0], [0, 0], [0, 0]]}}},
                {"ty": "st", "nm": "st", "c": {"a": 0, "k": INK}, "o": {"a": 0, "k": 85}, "w": {"a": 0, "k": 9}, "lc": 2, "lj": 2},
                {"ty": "tr", "p": {"a": 0, "k": [0, 0]}, "a": {"a": 0, "k": [0, 0]}, "s": {"a": 0, "k": [100, 100]}, "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100}},
            ],
        },
        # Friendly smile arc
        {
            "ty": "gr", "nm": "smile",
            "it": [
                {"ty": "sh", "nm": "p", "ks": {"a": 0, "k": arc_path(cx, cy + 20, 44, 34, 28, 152, 14)}},
                {"ty": "st", "nm": "st", "c": {"a": 0, "k": INK}, "o": {"a": 0, "k": 90}, "w": {"a": 0, "k": 10}, "lc": 2, "lj": 2},
                {"ty": "tr", "p": {"a": 0, "k": [0, 0]}, "a": {"a": 0, "k": [0, 0]}, "s": {"a": 0, "k": [100, 100]}, "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100}},
            ],
        },
    ]

    # Smooth vertical accent scan line sweeping top <-> bottom
    scan_layer = {
        "ddd": 0, "ind": 2, "ty": 4, "nm": "scan_beam", "sr": 1,
        "ks": {
            "o": {
                "a": 1,
                "k": [
                    {"t": 0, "s": [0], "i": {"x": [0.22], "y": [1]}, "o": {"x": [0.4], "y": [0]}},
                    {"t": 16, "s": [95], "i": {"x": [0.22], "y": [1]}, "o": {"x": [0.4], "y": [0]}},
                    {"t": 104, "s": [95], "i": {"x": [0.22], "y": [1]}, "o": {"x": [0.4], "y": [0]}},
                    {"t": 120, "s": [0]},
                ],
            },
            "r": {"a": 0, "k": 0},
            "p": {
                "a": 1,
                "k": [
                    {"t": 0, "s": [cx, cy - 82, 0], "i": {"x": [0.42], "y": [1]}, "o": {"x": [0.58], "y": [0]}},
                    {"t": 60, "s": [cx, cy + 82, 0], "i": {"x": [0.42], "y": [1]}, "o": {"x": [0.58], "y": [0]}},
                    {"t": 120, "s": [cx, cy - 82, 0]},
                ],
            },
            "a": {"a": 0, "k": [cx, cy, 0]},
            "s": {"a": 0, "k": [100, 100, 100]},
        },
        "ao": 0,
        "shapes": [{
            "ty": "gr", "nm": "beam",
            "it": [
                {"ty": "rc", "nm": "r", "p": {"a": 0, "k": [cx, cy]}, "s": {"a": 0, "k": [196, 6]}, "r": {"a": 0, "k": 3}},
                {"ty": "fl", "nm": "fl", "c": {"a": 0, "k": ACCENT}, "o": {"a": 0, "k": 100}, "r": 1},
                {"ty": "tr", "p": {"a": 0, "k": [0, 0]}, "a": {"a": 0, "k": [0, 0]}, "s": {"a": 0, "k": [100, 100]}, "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100}},
            ],
        }],
        "ip": 0, "op": 120, "st": 0, "bm": 0,
    }

    return {
        "v": "5.7.4", "fr": 60, "ip": 0, "op": 120, "w": 400, "h": 400,
        "nm": "face_unlock", "ddd": 0, "assets": [],
        "layers": [
            scan_layer,
            {
                "ddd": 0, "ind": 1, "ty": 4, "nm": "face_frame", "sr": 1,
                "ks": {
                    "o": {"a": 0, "k": 100}, "r": {"a": 0, "k": 0},
                    "p": {"a": 0, "k": [cx, cy, 0]}, "a": {"a": 0, "k": [cx, cy, 0]},
                    "s": {"a": 0, "k": [100, 100, 100]},
                },
                "ao": 0, "shapes": shapes, "ip": 0, "op": 120, "st": 0, "bm": 0,
            },
        ],
    }


for name, fn in (("fingerprint_unlock", make_fingerprint_lottie), ("face_unlock", make_face_lottie)):
    path = f"{OUT}/{name}.json"
    with open(path, "w", encoding="utf-8") as f:
        json.dump(fn(), f)
    print("wrote", path)
