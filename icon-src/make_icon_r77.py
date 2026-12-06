#!/usr/bin/env python3
"""Round 77: new launcher foreground for エコーダッシュボード.

A dashboard gauge: a 270-degree arc with tick marks, coloured
segments (teal -> ice -> amber) and an amber needle, drawn on a
transparent canvas. The adaptive-icon background layer (night-navy
gradient) shows through. Drawn at 4x and downscaled to 432x432.
"""
import math
from PIL import Image, ImageDraw

S = 4                      # supersample factor
W = 432 * S                # 1728
CX, CY = W // 2, int(W * 0.485)
R_OUT = 138 * S            # outer radius of the gauge ring (<= circle-mask safe)
R_IN = 112 * S             # inner radius of the gauge ring
START, END = 135.0, 405.0  # PIL arc angles: 270-degree sweep, opening at bottom

img = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(img)

def pt(angle_deg, r):
    a = math.radians(angle_deg)
    return (CX + r * math.cos(a), CY + r * math.sin(a))

# --- gauge ring segments -------------------------------------------------
# teal (low) 135-255, ice (mid) 255-345, amber (high) 345-405
segs = [(135.0, 258.0, (62, 198, 167, 255)),
        (258.0, 342.0, (214, 230, 255, 255)),
        (342.0, 405.0, (255, 180, 84, 255))]
box = [CX - R_OUT, CY - R_OUT, CX + R_OUT, CY + R_OUT]
for a0, a1, col in segs:
    d.arc(box, start=a0, end=a1, fill=col, width=R_OUT - R_IN)

# rounded segment caps
for a, col in [(135.0, segs[0][2]), (405.0, segs[2][2])]:
    x, y = pt(a, (R_OUT + R_IN) / 2)
    r = (R_OUT - R_IN) / 2
    d.ellipse([x - r, y - r, x + r, y + r], fill=col)

# --- tick marks ------------------------------------------------------------
for i in range(19):  # every 15 degrees over the 270-degree sweep
    a = START + i * 15.0
    major = (i % 3 == 0)
    r0 = R_IN - (16 * S if major else 10 * S)
    r1 = R_IN - 3 * S
    x0, y0 = pt(a, r0)
    x1, y1 = pt(a, r1)
    d.line([x0, y0, x1, y1], fill=(235, 242, 255, 255),
           width=(5 * S if major else 3 * S))

# --- needle (pointing up-right, ~ -50 deg in PIL coords = 310) ------------
na = 312.0
tip = pt(na, R_IN - 22 * S)
tail = pt(na + 180.0, 26 * S)
# perpendicular for the tapered base
pa = math.radians(na + 90.0)
bw = 11 * S
b1 = (CX + bw * math.cos(pa), CY + bw * math.sin(pa))
b2 = (CX - bw * math.cos(pa), CY - bw * math.sin(pa))
d.polygon([tip, b1, tail, b2], fill=(255, 180, 84, 255))

# --- hub -------------------------------------------------------------------
hr = 21 * S
d.ellipse([CX - hr, CY - hr, CX + hr, CY + hr], fill=(223, 233, 255, 255))
hr2 = 12 * S
d.ellipse([CX - hr2, CY - hr2, CX + hr2, CY + hr2], fill=(16, 26, 54, 255))

# --- three small widget tiles under the gauge ------------------------------
tile = 17 * S
gap = 10 * S
ty = CY + R_OUT + 26 * S
tx0 = CX - (3 * tile + 2 * gap) // 2
for i, col in enumerate([(62, 198, 167, 255), (143, 182, 255, 255), (255, 180, 84, 255)]):
    x = tx0 + i * (tile + gap)
    d.rounded_rectangle([x, ty, x + tile, ty + tile], radius=5 * S, fill=col)

img = img.resize((432, 432), Image.LANCZOS)
img.save("app/src/main/res/drawable/ic_launcher_foreground.png")
img.save("icon-src/ic_launcher_foreground_r77.png")
print("saved foreground 432x432")
