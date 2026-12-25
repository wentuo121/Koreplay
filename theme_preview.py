#!/usr/bin/env python3
"""Feiplay 流畅版四套实心深色主题预览图。配色与 TvFrostedUi.kt FluentTheme 完全一致。"""
from PIL import Image, ImageDraw, ImageFont

W, H = 1600, 900
BOLD = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
REG = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"

def font(path, size):
    return ImageFont.truetype(path, size)

# name, desc, bg, surface, surfaceHigh, surfaceHighest, text, textSub, accent, onAccent, line, primaryContainer
THEMES = [
    ("深海蓝", "现行 · 冷静蓝灰", "0E1116", "171C24", "1F2631", "28313F", "F2F5F9", "A7B0BE", "4CC9F0", "06222E", "2C3542", "17394A"),
    ("石墨黑", "纯黑底 · 琥珀点缀", "0B0B0D", "161619", "1F1F23", "2A2A30", "F4F4F5", "A8A8B0", "F5B63F", "241A05", "2E2E34", "3A2C10"),
    ("墨绿", "深绿底 · 翡翠强调", "0A120E", "12201A", "1A2D23", "243B2F", "EDF5F0", "A3B8AC", "3ED598", "052E1E", "264435", "123B2A"),
    ("暗紫红", "酒红底 · 玫瑰强调", "140D12", "21141D", "2D1C28", "3B2634", "F7EEF3", "BCA6B4", "F06BA8", "2E0A1A", "40293A", "471A30"),
]

def c(hexstr):
    return tuple(int(hexstr[i:i+2], 16) for i in (0, 2, 4))

def rr(d, box, radius, **kw):
    d.rounded_rectangle(box, radius=radius, **kw)

img = Image.new("RGB", (W, H), (10, 10, 12))
d = ImageDraw.Draw(img)
d.text((48, 34), "Feiplay 流畅版 · 四套实心深色主题", font=font(BOLD, 40), fill=(245, 245, 247))
d.text((48, 92), "零模糊零玻璃 · 焦点统一白不变 · 设置右栏直接切换、即时生效、重启保留", font=font(REG, 22), fill=(160, 160, 170))

# poster art placeholder hues per card (same across themes)
ART = [(58, 74, 110), (110, 70, 52), (52, 96, 84), (96, 58, 88)]
TITLES = ["复仇者联盟5", "云初令", "夜行杀机", "哈利·波特"]

pw, ph = 740, 330
positions = [(48, 140), (812, 140), (48, 510), (812, 510)]

for (name, desc, bg, surf, high, highest, text, sub, accent, on_acc, line, prim_cont), (x, y) in zip(THEMES, positions):
    # panel = mini TV screen
    rr(d, (x, y, x + pw, y + ph), 20, fill=c(bg), outline=c(line), width=2)
    # top nav
    d.text((x + 26, y + 18), "Feiplay", font=font(BOLD, 24), fill=c(accent))
    nav = ["首页", "直播", "短剧", "推荐", "设置"]
    nx = x + 150
    for i, label in enumerate(nav):
        tw = 76
        if i == 0:  # selected capsule = accent container
            rr(d, (nx, y + 14, nx + tw, y + 52), 19, fill=c(prim_cont))
            d.text((nx + tw/2, y + 33), label, font=font(BOLD, 19), fill=c(text), anchor="mm")
        else:
            d.text((nx + tw/2, y + 33), label, font=font(REG, 19), fill=c(sub), anchor="mm")
        nx += tw + 10
    # category chips
    chips = ["电影", "电视剧", "动漫", "综艺"]
    cx = x + 26
    for i, label in enumerate(chips):
        tw = 84
        if i == 1:  # focused chip = white fill dark text (focus stays white in all themes)
            rr(d, (cx, y + 66, cx + tw, y + 102), 18, fill=(255, 255, 255))
            d.text((cx + tw/2, y + 84), label, font=font(BOLD, 18), fill=(20, 20, 51), anchor="mm")
        else:
            rr(d, (cx, y + 66, cx + tw, y + 102), 18, fill=c(high))
            d.text((cx + tw/2, y + 84), label, font=font(REG, 18), fill=c(text), anchor="mm")
        cx += tw + 12
    # poster cards
    card_w, card_h, gap = 158, 104, 18
    for i in range(4):
        cx = x + 26 + i * (card_w + gap)
        cy = y + 118
        rr(d, (cx, cy, cx + card_w, cy + card_h), 12, fill=ART[i])
        # simple art: circle + slope
        d.ellipse((cx + card_w - 62, cy + 14, cx + card_w - 22, cy + 54), fill=tuple(min(255, v + 60) for v in ART[i]))
        d.polygon([(cx, cy + card_h), (cx + 70, cy + 52), (cx + card_w, cy + card_h)], fill=tuple(max(0, v - 26) for v in ART[i]))
        if i == 1:  # focused poster: white frame, whole card
            rr(d, (cx - 4, cy - 4, cx + card_w + 4, cy + card_h + 34), 14, outline=(255, 255, 255), width=4)
        d.text((cx + 2, cy + card_h + 8), TITLES[i], font=font(REG, 17), fill=c(text))
    # theme name + desc + swatches
    ty = y + ph - 58
    d.text((x + 26, ty), name, font=font(BOLD, 30), fill=c(text))
    d.text((x + 26 + 118, ty + 8), desc, font=font(REG, 19), fill=c(sub))
    swatches = [bg, surf, high, accent, text]
    sx = x + pw - 26 - len(swatches) * 44
    for s in swatches:
        rr(d, (sx, ty + 2, sx + 34, ty + 36), 8, fill=c(s), outline=c(line), width=1)
        sx += 44

img.save("/home/hatch/workspace/your_files/Feiplay-TV-主题预览.png")
print("saved")
