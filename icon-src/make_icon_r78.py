#!/usr/bin/env python3
"""Round 78: new launcher foreground for エコーダッシュボード.

Concept (user, 2026-12-07): the app is a dashboard FOR the Echo
Show, so the icon draws the dashboard as a SCREEN — a landscape
rounded-rectangle display (the Echo Show itself, on a small stand)
showing a simple dashboard face: a clock on the left and small
widget tiles (weather / calendar / music / news) on the right.
Simple shapes only, no text. Drawn at 4x and downscaled to 432x432
on a transparent canvas; the adaptive-icon background layer
(night-navy gradient) shows around it.
"""
import math
from PIL import Image, ImageDraw

S = 4                      # supersample factor
W = 432 * S                # 1728
img = Image.new("RGBA", (W, W), (0, 0, 0, 0))
d = ImageDraw.Draw(img)


def X(v):
    return v * S


def box(x0, y0, x1, y1):
    return [X(x0), X(y0), X(x1), X(y1)]


def pt(cx, cy, deg_from_up, length):
    """Point at an angle measured clockwise from 12 o'clock."""
    a = math.radians(deg_from_up)
    return (X(cx + length * math.sin(a)), X(cy - length * math.cos(a)))


BEZEL = (70, 98, 168, 255)       # #4662A8
STAND = (51, 71, 126, 255)       # #33477E
SCREEN = (11, 23, 55, 255)       # #0B1737
TILE = (34, 56, 110, 255)        # #22386E
WHITE = (233, 239, 255, 255)     # #E9EFFF
AMBER = (255, 180, 84, 255)      # #FFB454
SUN = (255, 207, 135, 255)       # #FFCF87
GREEN = (87, 230, 163, 255)      # #57E6A3
NOTE = (143, 216, 255, 255)      # #8FD8FF
TEAL = (62, 198, 167, 255)       # #3EC6A7
BAR = (185, 200, 238, 255)       # #B9C8EE

# --- stand (behind the screen) ---------------------------------------------
d.polygon([(X(198), X(291)), (X(234), X(291)), (X(242), X(301)), (X(190), X(301))], fill=STAND)
d.rounded_rectangle(box(182, 300, 250, 310), radius=int(X(4.5)), fill=STAND)

# --- screen ------------------------------------------------------------------
d.rounded_rectangle(box(92, 123, 340, 291), radius=int(X(24)), fill=BEZEL)
d.rounded_rectangle(box(101, 132, 331, 282), radius=int(X(17)), fill=SCREEN)

# --- clock (left) --------------------------------------------------------------
CX, CY, R = 150, 207, 39
d.ellipse(box(CX - R, CY - R, CX + R, CY + R), outline=WHITE, width=int(X(6)))
for deg in (0, 90, 180, 270):    # four tick marks
    x0, y0 = pt(CX, CY, deg, R - 9)
    x1, y1 = pt(CX, CY, deg, R - 4)
    d.line([x0, y0, x1, y1], fill=WHITE, width=int(X(3.5)))
hx, hy = pt(CX, CY, 305, 21)     # hour hand, 10:10
mx, my = pt(CX, CY, 60, 30)      # minute hand
d.line([X(CX), X(CY), hx, hy], fill=AMBER, width=int(X(6)))
d.line([X(CX), X(CY), mx, my], fill=AMBER, width=int(X(6)))
d.ellipse(box(CX - 5, CY - 5, CX + 5, CY + 5), fill=AMBER)

# --- widget tiles (right) ------------------------------------------------------
# weather tile
d.rounded_rectangle(box(202, 141, 259, 181), radius=int(X(9)), fill=TILE)
scx, scy = 230, 161
d.ellipse(box(scx - 9.5, scy - 9.5, scx + 9.5, scy + 9.5), fill=SUN)
for i in range(8):
    a = math.radians(i * 45)
    x0 = scx + 12.5 * math.cos(a)
    y0 = scy + 12.5 * math.sin(a)
    x1 = scx + 17 * math.cos(a)
    y1 = scy + 17 * math.sin(a)
    d.line([X(x0), X(y0), X(x1), X(y1)], fill=SUN, width=int(X(3)))

# calendar tile
d.rounded_rectangle(box(265, 141, 322, 181), radius=int(X(9)), fill=TILE)
d.rounded_rectangle(box(279, 149, 308, 173), radius=int(X(3)), outline=WHITE, width=int(X(3)))
d.rectangle(box(279, 149, 308, 155.5), fill=WHITE)
d.ellipse(box(290.3, 160.8, 296.7, 167.2), fill=GREEN)

# music tile (wide)
d.rounded_rectangle(box(202, 189, 322, 229), radius=int(X(9)), fill=TILE)
d.ellipse(box(218, 212, 230, 224), fill=NOTE)                    # note head
d.rectangle(box(227, 197, 231, 219), fill=NOTE)                  # stem
d.polygon([(X(227), X(197)), (X(241), X(193)), (X(241), X(201)), (X(231), X(204))], fill=NOTE)
for i, h in enumerate((11, 18, 8, 14)):                          # equalizer bars
    x = 254 + i * 15
    d.rounded_rectangle(box(x, 221 - h, x + 6.5, 221), radius=int(X(2)), fill=TEAL)

# news tile (wide)
d.rounded_rectangle(box(202, 237, 322, 273), radius=int(X(9)), fill=TILE)
for i, ln in enumerate((96, 70, 84)):
    y = 245 + i * 10.5
    d.rounded_rectangle(box(214, y, 214 + ln, y + 4.5), radius=int(X(2.2)), fill=BAR)

img = img.resize((432, 432), Image.LANCZOS)
img.save("app/src/main/res/drawable/ic_launcher_foreground.png")
img.save("icon-src/ic_launcher_foreground_r78.png")
print("saved foreground 432x432")
