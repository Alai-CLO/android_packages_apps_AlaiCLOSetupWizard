#!/usr/bin/env python3
# SPDX-FileCopyrightText: The Lunaris CLO Project
# SPDX-License-Identifier: Apache-2.0

"""Generates the Lunaris CLO Revived SetupWizard welcome_logo.json Lottie animation
from the exact crescent moon, 4-point star, and orbital ring geometry."""
import json
import math
import sys

OUT = sys.argv[1]
# Replaced at runtime by Illustrations.java with ?android:attr/colorAccent and ?android:attr/textColorPrimary
ACCENT = [0.91, 0.45, 0.2, 1]
INK = [0.1, 0.1, 0.1, 1]

# 512x512 canvas mapping 100x100 emblem space centered at (50, 50)
SCALE = 5.0
def map_pt(x, y):
    return [round((x - 50.0) * SCALE + 256.0, 2), round((y - 50.0) * SCALE + 256.0, 2)]


def arc_to_beziers(cx, cy, r, a_start, a_end, max_step=math.pi / 2.2):
    """Split circular arc from a_start to a_end (radians) into cubic bezier segments."""
    total = a_end - a_start
    n = max(1, int(math.ceil(abs(total) / max_step)))
    step = total / n
    k = (4.0 / 3.0) * math.tan(step / 4.0)
    segs = []
    for i in range(n):
        t0 = a_start + i * step
        t1 = t0 + step
        p0 = (cx + r * math.cos(t0), cy + r * math.sin(t0))
        p1 = (cx + r * math.cos(t1), cy + r * math.sin(t1))
        c1 = (p0[0] - k * r * math.sin(t0), p0[1] + k * r * math.cos(t0))
        c2 = (p1[0] + k * r * math.sin(t1), p1[1] - k * r * math.cos(t1))
        segs.append((p0, c1, c2, p1))
    return segs


def build_closed_shape(segments):
    v, i_t, o_t = [], [], []
    n = len(segments)
    for idx in range(n):
        p0, c1, _, _ = segments[idx]
        _, _, prev_c2, _ = segments[(idx - 1) % n]
        vp = map_pt(*p0)
        in_p = map_pt(*prev_c2)
        out_p = map_pt(*c1)
        v.append(vp)
        i_t.append([round(in_p[0] - vp[0], 2), round(in_p[1] - vp[1], 2)])
        o_t.append([round(out_p[0] - vp[0], 2), round(out_p[1] - vp[1], 2)])
    return {"c": True, "v": v, "i": i_t, "o": o_t}


def ease_kf(t1, v1, t2, v2):
    return [
        {
            "t": t1,
            "s": v1 if isinstance(v1, list) else [v1],
            "i": {"x": [0.2], "y": [1.0]},
            "o": {"x": [0.4], "y": [0.0]},
        },
        {
            "t": t2,
            "s": v2 if isinstance(v2, list) else [v2],
        },
    ]


def make_crescent_shape():
    # Fitted directly to Lunaris CLO Revived official pfp.png (residual < 1px)
    ox, oy, orad = 49.91, 50.01, 26.56
    ix, iy, irad = 60.91, 41.53, 23.70
    tip_top = (45.06, 23.90)
    tip_br = (73.93, 61.34)

    # Outer arc CCW (decreasing angle in screen coords) from tip_top through left/bottom to tip_br
    a_o_top = math.atan2(tip_top[1] - oy, tip_top[0] - ox)
    a_o_br = math.atan2(tip_br[1] - oy, tip_br[0] - ox)
    if a_o_br > a_o_top:
        a_o_br -= 2 * math.pi  # go long way around left & bottom
    outer_segs = arc_to_beziers(ox, oy, orad, a_o_top, a_o_br)

    # Inner arc CW (increasing angle in screen coords) from tip_br back through hollow to tip_top
    a_i_br = math.atan2(tip_br[1] - iy, tip_br[0] - ix)
    a_i_top = math.atan2(tip_top[1] - iy, tip_top[0] - ix)
    if a_i_top < a_i_br:
        a_i_top += 2 * math.pi
    inner_segs = arc_to_beziers(ix, iy, irad, a_i_br, a_i_top)

    return build_closed_shape(outer_segs + inner_segs)


def make_star_shape():
    cx, cy = 64.18, 38.24
    rx, ry = 5.09, 5.21
    # Quad curve Q(c) from p0 to p1 -> cubic c1 = p0 + 2/3*(c - p0), c2 = p1 + 2/3*(c - p1)
    def qseg(p0, c, p1):
        c1 = (p0[0] + (2.0 / 3.0) * (c[0] - p0[0]), p0[1] + (2.0 / 3.0) * (c[1] - p0[1]))
        c2 = (p1[0] + (2.0 / 3.0) * (c[0] - p1[0]), p1[1] + (2.0 / 3.0) * (c[1] - p1[1]))
        return (p0, c1, c2, p1)

    top = (cx, cy - ry)
    right = (cx + rx, cy)
    bottom = (cx, cy + ry)
    left = (cx - rx, cy)
    ctr = (cx, cy)
    return build_closed_shape([
        qseg(top, ctr, right),
        qseg(right, ctr, bottom),
        qseg(bottom, ctr, left),
        qseg(left, ctr, top),
    ])


def make_welcome_lottie():
    star_pos = map_pt(64.18, 38.24)

    ring_group = {
        "ty": "gr",
        "nm": "orbital_ring",
        "it": [
            {
                "ty": "el",
                "nm": "ring",
                "p": {"a": 0, "k": [256, 256]},
                "s": {"a": 0, "k": [420, 420]},
            },
            {
                "ty": "st",
                "nm": "ring_stroke",
                "c": {"a": 0, "k": INK},
                "o": {"a": 1, "k": ease_kf(0, 0, 68, 28)},
                "w": {"a": 0, "k": 5},
                "lc": 2,
                "lj": 2,
            },
            {
                "ty": "tm",
                "nm": "ring_trim",
                "s": {"a": 0, "k": 0},
                "e": {"a": 1, "k": ease_kf(0, 0, 92, 100)},
                "o": {"a": 0, "k": -90},
            },
            {
                "ty": "tr",
                "p": {"a": 0, "k": [0, 0]},
                "a": {"a": 0, "k": [0, 0]},
                "s": {"a": 0, "k": [100, 100]},
                "r": {"a": 0, "k": 0},
                "o": {"a": 0, "k": 100},
            },
        ],
    }

    moon_group = {
        "ty": "gr",
        "nm": "crescent_moon",
        "it": [
            {"ty": "sh", "nm": "moon_path", "ks": {"a": 0, "k": make_crescent_shape()}},
            {
                "ty": "st",
                "nm": "moon_outline",
                "c": {"a": 0, "k": INK},
                "o": {"a": 1, "k": ease_kf(58, 100, 86, 0)},
                "w": {"a": 0, "k": 7},
                "lc": 2,
                "lj": 2,
            },
            {
                "ty": "tm",
                "nm": "moon_trim",
                "s": {"a": 0, "k": 0},
                "e": {"a": 1, "k": ease_kf(6, 0, 66, 100)},
                "o": {"a": 0, "k": 0},
            },
            {
                "ty": "fl",
                "nm": "moon_fill",
                "c": {"a": 0, "k": INK},
                "o": {"a": 1, "k": ease_kf(44, 0, 82, 100)},
                "r": 1,
            },
            {
                "ty": "tr",
                "p": {"a": 0, "k": [0, 0]},
                "a": {"a": 0, "k": [0, 0]},
                "s": {"a": 0, "k": [100, 100]},
                "r": {"a": 0, "k": 0},
                "o": {"a": 0, "k": 100},
            },
        ],
    }

    star_group = {
        "ty": "gr",
        "nm": "four_point_star",
        "it": [
            {"ty": "sh", "nm": "star_path", "ks": {"a": 0, "k": make_star_shape()}},
            {
                "ty": "fl",
                "nm": "star_fill",
                "c": {"a": 0, "k": INK},
                "o": {"a": 1, "k": ease_kf(60, 0, 74, 100)},
                "r": 1,
            },
            {
                "ty": "tr",
                "p": {"a": 0, "k": star_pos},
                "a": {"a": 0, "k": star_pos},
                "s": {
                    "a": 1,
                    "k": [
                        {"t": 58, "s": [0, 0], "i": {"x": [0.2], "y": [1.0]}, "o": {"x": [0.4], "y": [0.0]}},
                        {"t": 78, "s": [118, 118], "i": {"x": [0.2], "y": [1.0]}, "o": {"x": [0.4], "y": [0.0]}},
                        {"t": 96, "s": [100, 100]},
                    ],
                },
                "r": {"a": 0, "k": 0},
                "o": {"a": 0, "k": 100},
            },
        ],
    }

    return {
        "v": "5.7.4",
        "fr": 60,
        "ip": 0,
        "op": 130,
        "w": 512,
        "h": 512,
        "nm": "lunaris_welcome_logo",
        "ddd": 0,
        "assets": [],
        "layers": [
            {
                "ddd": 0,
                "ind": 1,
                "ty": 4,
                "nm": "lunaris_emblem",
                "sr": 1,
                "ks": {
                    "o": {"a": 0, "k": 100},
                    "r": {"a": 0, "k": 0},
                    "p": {"a": 0, "k": [256, 256, 0]},
                    "a": {"a": 0, "k": [256, 256, 0]},
                    "s": {"a": 1, "k": ease_kf(0, [88, 88, 100], 98, [100, 100, 100])},
                },
                "ao": 0,
                "shapes": [ring_group, moon_group, star_group],
                "ip": 0,
                "op": 130,
                "st": 0,
                "bm": 0,
            }
        ],
    }


def main():
    out_path = f"{OUT}/welcome_logo.json"
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(make_welcome_lottie(), f)
    print("wrote", out_path)


if __name__ == "__main__":
    main()
