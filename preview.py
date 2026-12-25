#!/usr/bin/env python3
"""Feiplay TV 流畅版预览渲染：参数与代码同源
FluentColors: bg #0E1116 surface #171C24 high #1F2631 highest #28313F text #F2F5F9 sub #A7B0BE accent #4CC9F0 line #2C3542
首页6列海报墙(原生RecyclerView) 焦点只描边不缩放四边包卡; 详情海报屏宽19%+小窗16:9; 播放器12文字钮左右循环; 设置17项
本地模拟非真机，海报为示例色块。"""
from PIL import Image, ImageDraw, ImageFont
import os, subprocess, math

W,H=1600,900
BG=(14,17,22); SURF=(23,28,36); HIGH=(31,38,49); HIGHEST=(40,49,63)
TEXT=(242,245,249); SUB=(167,176,190); ACCENT=(76,201,240); LINE=(44,53,66)
FB="/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
FR="/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
def f(sz,bold=False): return ImageFont.truetype(FB if bold else FR, sz)
def rr(d,box,r,fill=None,outline=None,width=1):
    d.rounded_rectangle(box,radius=r,fill=fill,outline=outline,width=width)
def txt(d,xy,s,sz=24,color=TEXT,bold=False,anchor="la"):
    d.text(xy,s,font=f(sz,bold),fill=color,anchor=anchor)
def badge(d):
    txt(d,(W-24,H-18),"本地模拟预览 · 非真机录屏 · 海报为示例",20,SUB,anchor="ra")

POSTER_COLORS=[(58,84,120),(120,64,58),(52,102,84),(96,72,128),(128,96,44),(44,96,110),
               (110,52,84),(64,110,64),(84,64,44),(52,64,128),(128,72,52),(72,96,96)]
TITLES=["长安的荔枝","山海情缘","夜行列车","雾都疑案","春风十里","星辰大海",
        "江湖夜雨","人间烟火","边城往事","云端之上","故乡的云","大江大河"]
NOTES=["更新至12集","全24集","4K","更新至8集","全36集","杜比视界",
       "更新至20集","全40集","4K","更新至6集","全18集","完结"]

def poster(d,x,y,w,h,i,focused=False):
    s=1.0  # 焦点只描边不缩放，框严丝合缝包卡
    cx,cy=x+w/2,y+h/2; w2,h2=w*s,h*s; x,y=cx-w2/2,cy-h2/2
    rr(d,[x,y,x+w2,y+h2],14,fill=SURF,outline=(255,255,255) if focused else LINE,width=4 if focused else 2)
    ph=h2-52
    rr(d,[x+8,y+8,x+w2-8,y+8+ph],10,fill=POSTER_COLORS[i%12])
    txt(d,(x+w2/2,y+8+ph/2),TITLES[i%12][:4],30,(255,255,255),True,"ma")
    # note badge
    nw=d.textlength(NOTES[i%12],font=f(18))+16
    rr(d,[x+w2-8-nw,y+8+ph-34,x+w2-8,y+8+ph],6,fill=(0,0,0))
    txt(d,(x+w2-16,y+8+ph-30),NOTES[i%12],18,(255,255,255),anchor="ra")
    txt(d,(x+10,y+h2-42),TITLES[i%12],22,TEXT)

def topnav(d,active=0):
    txt(d,(48,34),"Feiplay",34,TEXT,True)
    txt(d,(48,76),"流畅版",18,ACCENT)
    tabs=["推荐","直播","短剧","追剧","历史","收藏","搜索","设置"]
    x=300
    for i,t in enumerate(tabs):
        w=d.textlength(t,font=f(26,True))+44
        if i==active:
            rr(d,[x,34,x+w,84],25,fill=(255,255,255))
            txt(d,(x+w/2,44),t,26,BG,True,"ma")
        else:
            txt(d,(x+w/2,44),t,26,SUB,anchor="ma")
        x+=w+14

def home(focus_idx):
    im=Image.new("RGB",(W,H),BG); d=ImageDraw.Draw(im)
    topnav(d,0)
    cats=["全部","电影","剧集","综艺","动漫","纪录片","少儿"]
    x=48
    for i,c in enumerate(cats):
        w=d.textlength(c,font=f(24))+40
        rr(d,[x,116,x+w,164],24,fill=HIGHEST if i==1 else SURF,outline=ACCENT if i==1 else LINE,width=2)
        txt(d,(x+w/2,126),c,24,TEXT if i==1 else SUB,anchor="ma")
        x+=w+14
    txt(d,(W-48,126),"继续播放 ›",22,SUB,anchor="ra")
    cols=6; gap=16; mx=48; cw=(W-mx*2-gap*(cols-1))/cols; ch=322
    for i in range(12):
        r,c=divmod(i,cols)
        poster(d,mx+c*(cw+gap),188+r*(ch+gap),cw,ch,i,focused=(i==focus_idx))
    badge(d); return im

def search(focus_key=0,typed=""):
    im=Image.new("RGB",(W,H),BG); d=ImageDraw.Draw(im)
    topnav(d,6)
    # left keyboard panel 396dp scaled
    rr(d,[48,116,48+560,860],22,fill=SURF,outline=LINE,width=2)
    rr(d,[72,140,584,204],14,fill=HIGH,outline=LINE,width=2)
    txt(d,(92,156),typed or "输入拼音首字母，如：CADD",26,TEXT if typed else SUB)
    rows=["ABCDEFG","HIJKLMN","OPQRSTU","VWXYZ"]
    y=228
    for r,row in enumerate(rows):
        x=72; kw=(512-6*10)/7
        for c,ch in enumerate(row):
            foc=(r*7+c==focus_key)
            rr(d,[x,y,x+kw,y+68],12,fill=(255,255,255) if foc else HIGH,outline=LINE,width=2)
            txt(d,(x+kw/2,y+16),ch,28,BG if foc else TEXT,True,"ma")
            x+=kw+10
        y+=80
    # delete/clear row
    x=72; kw=(512-6*10)/7
    for label,span in [("删除",2),("清空",2),("空格",3)]:
        w=kw*span+10*(span-1)
        rr(d,[x,y,x+w,y+68],12,fill=HIGH,outline=LINE,width=2)
        txt(d,(x+w/2,y+18),label,24,TEXT,anchor="ma"); x+=w+10
    y+=80
    rr(d,[72,y,584,y+68],12,fill=HIGHEST,outline=LINE,width=2)
    txt(d,(328,y+18),"搜 索",26,TEXT,True,"ma")
    txt(d,(72,y+84),"最右列右键进来源栏 · 来源栏左键回键盘",19,SUB)
    # right results
    rr(d,[640,116,1552,860],22,fill=(18,22,29),outline=LINE,width=2)
    txt(d,(672,140),"来源",24,SUB,True)
    for i,s in enumerate(["源一","源二","源三"]):
        rr(d,[672,184+i*64,860,184+i*64+52],12,fill=HIGHEST if i==0 else SURF,outline=ACCENT if i==0 else LINE,width=2)
        txt(d,(692,196+i*64),s,24,TEXT)
    cols=4; gap=16; mx=892; cw=(1552-mx-24-gap*(cols-1))/cols; ch=cw/0.75+52
    for i in range(8):
        r,c=divmod(i,cols)
        poster(d,mx+c*(cw+gap),140+r*(ch+gap),cw,ch,i,focused=False)
    badge(d); return im

def detail(focus_ep=4):
    im=Image.new("RGB",(W,H),BG); d=ImageDraw.Draw(im)
    # 左栏 360dp(按1280宽换算x1.25=450px): 上播放小窗16:9, 下海报屏宽19%=304px居中
    rr(d,[40,40,490,293],14,fill=(24,32,44),outline=LINE,width=2)
    txt(d,(265,150),"播放小窗 16:9",26,SUB,True,"ma")
    px=40+(450-304)//2
    rr(d,[px,313,px+304,313+456],14,fill=POSTER_COLORS[0],outline=LINE,width=2)
    txt(d,(px+152,500),"长安的荔枝",36,(255,255,255),True,"ma")
    txt(d,(265,792),"正在播放 05 · 蓝光4K",20,SUB,anchor="ma")
    x=530
    # 信息卡实心深色收紧
    rr(d,[x,40,1560,210],16,fill=HIGH,outline=LINE,width=2)
    txt(d,(x+24,56),"长安的荔枝",40,TEXT,True)
    txt(d,(x+24,112),"2026 · 剧情 / 历史 · 8.7分",23,ACCENT)
    txt(d,(x+24,150),"演员：雷佳音,岳云鹏,冯嘉怡……",23,SUB)
    txt(d,(x+24,182),"备注：HD",23,SUB)
    rr(d,[x,230,x+400,298],34,fill=(255,255,255))
    txt(d,(x+200,248),"▶ 继续播放 · 05",27,BG,True,"ma")
    for i,label in enumerate(["收藏","简介"]):
        bx=x+424+i*150
        rr(d,[bx,230,bx+134,298],34,fill=HIGH,outline=LINE,width=2)
        txt(d,(bx+67,248),label,26,TEXT,anchor="ma")
    txt(d,(x,326),"播放源",25,TEXT,True)
    for i,label in enumerate(["蓝光-2","蓝光4K","4K","蓝光-1","蓝光","小艺"]):
        bx=x+i*172
        rr(d,[bx,364,bx+156,420],28,fill=(23,57,74) if i==1 else SURF,outline=ACCENT if i==1 else LINE,width=2)
        txt(d,(bx+78,378),label,24,ACCENT if i==1 else SUB,anchor="ma")
    txt(d,(x,444),"合集  正在播放：05",25,TEXT,True)
    cols=6; gap=12; cw=(1560-x-gap*(cols-1))/cols
    for i in range(24):
        r,c=divmod(i,cols); bx=x+c*(cw+gap); by=488+r*80
        foc=(i==focus_ep)
        rr(d,[bx,by,bx+cw,by+68],12,fill=(255,255,255) if foc else ((23,57,74) if i==4 else HIGH),
           outline=(255,255,255) if foc else LINE,width=3 if foc else 2)
        txt(d,(bx+cw/2,by+18),f"第{i+1}集",25,BG if foc else TEXT,True,"ma")
    badge(d); return im

def player(focus_btn=0,brightness=None):
    im=Image.new("RGB",(W,H),BG); d=ImageDraw.Draw(im)
    # video area solid dark scene
    d.rectangle([0,0,W,H],fill=(24,32,44))
    d.ellipse([1050,80,1500,430],fill=(44,64,88))
    d.rectangle([0,560,W,H],fill=(16,22,32))
    txt(d,(800,300),"画面示例",36,(140,160,180),anchor="ma")
    if brightness is not None:
        # 亮度黑遮罩: 50%=15%黑, 100%=0原画面全亮, 2%=88%黑
        pass
    # top title + status solid pills
    rr(d,[48,40,520,128],18,fill=SURF,outline=LINE,width=2)
    txt(d,(72,54),"长安的荔枝",30,TEXT,True)
    txt(d,(72,92),"第3集",22,SUB)
    rr(d,[1180,40,1552,100],30,fill=SURF,outline=LINE,width=2)
    txt(d,(1366,56),"4K · 12.4 MB/s · 21:30",24,TEXT,anchor="ma")
    # bottom dock solid
    rr(d,[48,668,1552,856],24,fill=SURF,outline=LINE,width=2)
    txt(d,(76,692),"12:34",24,TEXT)
    txt(d,(1524,692),"-32:10 / 44:44",24,SUB,anchor="ra")
    rr(d,[76,732,1524,742],5,fill=LINE)
    rr(d,[76,732,76+1448*0.28,742],5,fill=ACCENT)
    d.ellipse([76+1448*0.28-10,727,76+1448*0.28+10,747],fill=(255,255,255))
    btns=["暂停","上一集","下一集","选集","音轨 2条","字幕 开","弹幕 开","倍速 1.0×","亮度","跳过片头 01:30","跳过片尾 00:45","设置"]
    weights=[1,1.15,1.15,1,1.15,1,1.1,1.1,1,1.9,1.9,1]
    total=sum(weights); avail=1448-11*8; x=76
    for i,(label,wgt) in enumerate(zip(btns,weights)):
        w=avail*wgt/total; foc=(i==focus_btn)
        rr(d,[x,764,x+w,832],34,fill=(255,255,255) if foc else HIGH,outline=(255,255,255) if foc else LINE,width=3 if foc else 2)
        txt(d,(x+w/2,782),label,23 if len(label)>6 else 25,BG if foc else TEXT,True,"ma")
        x+=w+8
    if brightness is not None:
        rr(d,[560,300,1040,560],20,fill=SURF,outline=LINE,width=2)
        txt(d,(800,330),"亮度",30,TEXT,True,"ma")
        txt(d,(800,386),f"{brightness}%",44,ACCENT,True,"ma")
        rr(d,[620,470,980,484],7,fill=LINE)
        rr(d,[620,470,620+360*brightness/100,484],7,fill=(255,150,60))
        d.ellipse([620+360*brightness/100-14,463,620+360*brightness/100+14,491],fill=(255,255,255),outline=(255,150,60),width=4)
        txt(d,(620,502),"暗",20,SUB); txt(d,(800,502),"50% 基准",20,SUB,anchor="ma"); txt(d,(980,502),"亮",20,SUB,anchor="ra")
    badge(d); return im

def live(focus_ch=1):
    im=Image.new("RGB",(W,H),BG); d=ImageDraw.Draw(im)
    topnav(d,1)
    # groups
    rr(d,[48,116,348,860],18,fill=SURF,outline=LINE,width=2)
    for i,g in enumerate(["央视","卫视","地方","少儿","影视"]):
        y=140+i*72
        rr(d,[68,y,328,y+58],12,fill=HIGHEST if i==0 else SURF,outline=ACCENT if i==0 else LINE,width=2)
        txt(d,(92,y+14),g,26,TEXT)
    # channels single focus
    rr(d,[372,116,872,860],18,fill=SURF,outline=LINE,width=2)
    chans=["CCTV-1 综合","CCTV-2 财经","CCTV-3 综艺","CCTV-4 中文国际","CCTV-5 体育","CCTV-6 电影","CCTV-8 电视剧","CCTV-13 新闻"]
    for i,c in enumerate(chans):
        y=140+i*84; foc=(i==focus_ch)
        rr(d,[392,y,852,y+68],12,fill=(255,255,255) if foc else HIGH,outline=(255,255,255) if foc else LINE,width=3 if foc else 2)
        txt(d,(416,y+18),c,26,BG if foc else TEXT,True)
    # epg
    rr(d,[896,116,1552,860],18,fill=(18,22,29),outline=LINE,width=2)
    txt(d,(928,140),"节目单",28,TEXT,True)
    for i,(t,name) in enumerate([("19:00","新闻联播"),("19:30","天气预报"),("19:38","焦点访谈"),("20:00","黄金档剧场"),("21:00","晚间新闻")]):
        y=204+i*76
        txt(d,(928,y),t,24,ACCENT if i==1 else SUB,True)
        txt(d,(1040,y),name,26,TEXT if i==1 else SUB)
    badge(d); return im

def settings(focus_row=0):
    # 与代码 TvSettingsHome 同布局：标题行 + 左列表(0.42) + 右说明面板(0.58，不吃焦点)
    im=Image.new("RGB",(W,H),BG); d=ImageDraw.Draw(im)
    txt(d,(48,36),"设置",44,TEXT,True)
    txt(d,(1552,52),"共 17 项 · 上下选择 · 确认进入",22,SUB,anchor="ra")
    items=["接口配置","直播配置","短剧源归类","TMDB 配置","播放设置","弹幕外观","主题与外观","首页DIY","底部导航栏","壁纸背景","备份与同步","存储与缓存","日志与诊断","插件管理","更新日志","免责声明","关于 Feiplay"]
    descs=["点播接口、线路与站点配置","直播源订阅与频道配置","短剧源的归类与显示","海报、评分与演职员信息","播放内核、跳过片头片尾与倍速","弹幕字号、透明度与显示区域","流畅版固定实心深色，字号等仍可调","流畅版首页固定原生海报墙","导航栏布局与材质","流畅版固定纯色背景，不加载壁纸图层","配置备份、恢复与云同步","缓存占用与清理","运行日志与故障排查","插件安装、更新与开关","每个版本的更新内容","使用前请先阅读","版本信息与开源说明"]
    # 左列表滚动窗口：焦点行保持可见
    start_row=max(0,min(focus_row-4,len(items)-9))
    for vi in range(9):
        i=start_row+vi; y=116+vi*82; foc=(i==focus_row)
        rr(d,[48,y,48+620,y+70],16,fill=(255,255,255) if foc else SURF,outline=(255,255,255) if foc else LINE,width=3 if foc else 2)
        txt(d,(76,y+20),items[i],28,BG if foc else TEXT,True)
    # 右说明面板
    rr(d,[700,116,1552,854],24,fill=SURF,outline=LINE,width=2)
    rr(d,[748,160,832,244],18,fill=HIGHEST,outline=LINE,width=2)
    txt(d,(790,186),"设",36,ACCENT,True,"ma")
    txt(d,(748,276),items[focus_row],42,TEXT,True)
    txt(d,(748,344),descs[focus_row],26,SUB)
    if focus_row==16:
        rr(d,[748,404,980,456],26,fill=HIGH,outline=LINE,width=2)
        txt(d,(864,416),"v1.6.0 · 流畅版",24,ACCENT,True,"ma")
    badge(d); return im

def main():
    out="/tmp/fluent_preview_frames"; os.makedirs(out,exist_ok=True)
    frames=[]
    def add(im,n=12): frames.extend([im]*n)
    for idx in [0,1,2,3,9,10]:
        add(home(idx),10)
    for k in [0,1,2,9]:
        add(search(k,""),8)
    add(search(2,"CA"),14)
    for ep in [2,3,4,12]:
        add(detail(ep),10)
    for b in [0,1,2,4,9,10]:
        add(player(b),9)
    add(player(8,brightness=50),10)
    add(player(8,brightness=80),12)
    add(player(8,brightness=30),10)
    for ch in [1,2,3]:
        add(live(ch),10)
    for r in [0,4,8,16]:
        add(settings(r),10)
    for i,im in enumerate(frames):
        im.save(f"{out}/{i:04d}.png")
    dest=os.path.expanduser("~/workspace/your_files/Feiplay-TV-fluent-预览.mp4")
    subprocess.run(["ffmpeg","-y","-framerate","10","-i",f"{out}/%04d.png",
                    "-c:v","libx264","-pix_fmt","yuv420p","-crf","20",dest],
                   check=True,capture_output=True)
    print(dest, len(frames)/10, "sec")

if __name__=="__main__":
    main()
