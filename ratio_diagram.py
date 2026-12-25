#!/usr/bin/env python3
"""详情页新比例图 1600x900，参数与代码一致：
小窗 usableWidth*0.48 上限614dp 16:9；左下海报宽上限196dp 2:3 与正在播信息并排；
右栏约52%：信息卡(简介5行/现代4行)→继续播放/收藏/简介→播放源→合集→选集；
集数<=12 时区块间距+16dp、选集格72dp高、选集下补剧情简介卡填满右下。
本地模拟示意，非真机截图。"""
from PIL import Image, ImageDraw, ImageFont

W, H = 1600, 900
BG = (14, 17, 22); SURF = (23, 28, 36); HIGH = (31, 38, 49); HIGHEST = (40, 49, 63)
TEXT = (242, 245, 249); SUB = (167, 176, 190); ACCENT = (76, 201, 240); LINE = (44, 53, 66)
BLUE = (47, 95, 143)
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
FR = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
def f(sz, bold=False): return ImageFont.truetype(FB if bold else FR, sz)
def rr(d, box, r, fill=None, outline=None, width=1):
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)
def txt(d, xy, s, sz=24, color=TEXT, bold=False, anchor="la"):
    d.text(xy, s, font=f(sz, bold), fill=color, anchor=anchor)
def tag(d, x, y, s):
    w = d.textlength(s, font=f(21, True)) + 24
    rr(d, [x, y, x + w, y + 36], 18, fill=ACCENT)
    txt(d, (x + 12, y + 5), s, 21, (6, 34, 46), True)
    return w

img = Image.new("RGB", (W, H), BG)
d = ImageDraw.Draw(img)

# 左栏 48% = 768px (614dp)，小窗 16:9 = 768x432
rr(d, [16, 16, 784, 448], 14, fill=(30, 70, 60), outline=LINE, width=2)
txt(d, (400, 180), "播放小窗（有画面）", 36, TEXT, True, "ma")
txt(d, (400, 238), "16 : 9", 28, SUB, anchor="ma")
# 旧小窗虚线框：28% 橙 / 40% 黄
for (w,h,c,lab) in [(448,252,(255,150,60),"旧28%"),(640,360,(255,220,90),"上一版40%")]:
    for x in range(16, 16+w, 18):
        d.line([x, 16+h, min(x+9,16+w), 16+h], fill=c, width=3)
    for y in range(16, 16+h, 18):
        d.line([16+w, y, 16+w, min(y+9,16+h)], fill=c, width=3)
    txt(d, (24, 16+h-30), lab, 19, c)
tag(d, 24, 398, "新小窗：屏宽48% · 614dp")

# 左下：海报 196dp=245px 宽 2:3 + 信息并排
rr(d, [32, 472, 277, 840], 14, fill=(90, 70, 110), outline=LINE, width=2)
txt(d, (154, 632), "海报", 30, TEXT, True, "ma")
tag(d, 32, 796, "海报196dp")
txt(d, (300, 482), "剧名（两行）", 30, TEXT, True)
txt(d, (300, 537), "正在播放 线路1 · 蓝光", 23, ACCENT)
txt(d, (300, 587), "导演 / 演员", 22, SUB)
txt(d, (300, 622), "备注信息多行排满", 22, SUB)
txt(d, (300, 682), "年份 · 地区 · 类型", 22, SUB)
tag(d, 300, 796, "海报+信息并排填满左栏")

# 右栏 52% = 816..1584
RX = 816
for i, t in enumerate(["简介", "追更", "剧评", "推荐", "快搜"]):
    txt(d, (RX + i * 92, 22), t, 25, TEXT if i == 0 else SUB, i == 0)
# 信息卡
rr(d, [RX, 66, 1584, 250], 18, fill=BLUE, outline=LINE, width=2)
txt(d, (RX + 24, 84), "剧名", 30, TEXT, True)
txt(d, (RX + 24, 132), "来源胶囊 · 年份 · 类型", 22, (210, 230, 245))
txt(d, (RX + 24, 170), "简介显示5行（现代风格4行），不再两行就截断", 22, (220, 235, 250))
txt(d, (RX + 24, 205), "备注 / 导演 / 演员", 22, (220, 235, 250))
tag(d, RX + 560, 84, "右栏约52%排满")
# 播放行
for i, (t, w) in enumerate([("▶ 继续播放 · 线路1", 280), ("收藏", 110), ("简介", 110)]):
    x = RX + sum(v + 18 for _, v in [("a", 280), ("b", 110)][:i])
    rr(d, [x, 286, x + w, 346], 30, fill=HIGH, outline=LINE, width=2)
    txt(d, (x + w / 2, 300), t, 24, TEXT, anchor="ma")
# 播放源
txt(d, (RX, 378), "播放源", 24, TEXT, True)
for i, t in enumerate(["蓝光", "超清", "高清", "标清"]):
    x = RX + i * 132
    rr(d, [x, 418, x + 116, 472], 14, fill=ACCENT if i == 0 else HIGH, outline=LINE, width=2)
    txt(d, (x + 58, 432), t, 23, (6, 34, 46) if i == 0 else TEXT, i == 0, "ma")
# 合集 + 选集（少集数：格高72dp=90px）
txt(d, (RX, 504), "合集  正在播放：线路1", 24, TEXT, True)
for i, t in enumerate(["第1集", "第2集"]):
    x = RX + i * 230
    rr(d, [x, 544, x + 212, 634], 14, fill=ACCENT if i == 0 else HIGH, outline=(255, 255, 255) if i == 0 else LINE, width=4 if i == 0 else 2)
    txt(d, (x + 106, 572), t, 26, (6, 34, 46) if i == 0 else TEXT, i == 0, "ma")
tag(d, RX + 462, 560, "集数少：选集格72dp高")
# 剧情简介卡填底
rr(d, [RX, 658, 1584, 856], 16, fill=SURF, outline=LINE, width=2)
txt(d, (RX + 24, 674), "剧情简介", 25, TEXT, True)
txt(d, (RX + 24, 716), "集数少时选集下面补这一整块：简介全文最多6行 + 导演/演员/备注，", 22, SUB)
txt(d, (RX + 24, 750), "右下不再空一半屏。集数多时不显示，选集网格自然排满。", 22, SUB)
tag(d, RX + 470, 800, "简介卡填满右下")

txt(d, (1584, 868), "本地模拟示意图 · 非真机截图 · 参数与代码一致", 19, SUB, anchor="ra")
img.save("/home/hatch/workspace/your_files/Feiplay-TV-详情比例图.png")
print("saved")
