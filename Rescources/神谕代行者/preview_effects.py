"""Rasterize actual emitted effect vertices for visual inspection; not a game screenshot.
Run Gradle rienEffectsTest first. Uses the same SRC_ALPHA/ONE blend as the renderer.
"""
from pathlib import Path
import json
import numpy as np
from PIL import Image,ImageDraw,ImageFont

root=Path(__file__).resolve().parents[2]
data=root/'build/rien-effects-preview'
font=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',21)
small=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',16)
scenes=[('charge_-1','蓄力中 · 旋转拖影'),('charge_1','蓄满 · 交叉蓝光与扩散光晕'),
        ('charge_20','持续按住 · 弱交叉光与碎光'),('swing_3','出镰 · 弧形扫光'),
        ('cut_10.0_0','空挥 · 同样产生斩裂闪光'),('contact','命中 · 单道斩痕＋局部光斑'),
        ('cut_10.0_7','爆发收束 · 细长蓝白残痕'),('cut_10.0_24','消散 · 白芯先退、蓝光后退'),
        ('cut_1.0_0','仅突进一格 · 光效随路径缩短')]
canvas=Image.new('RGB',(2100,1410),'#151c2b')
def triangle(frame,points,colors):
    lo=np.maximum(np.floor(points.min(0)).astype(int),0)
    hi=np.minimum(np.ceil(points.max(0)).astype(int),[699,419])
    if np.any(hi<lo):return
    a,b,c=points;den=(b[1]-c[1])*(a[0]-c[0])+(c[0]-b[0])*(a[1]-c[1])
    if abs(den)<1e-6:return
    yy,xx=np.mgrid[lo[1]:hi[1]+1,lo[0]:hi[0]+1];xx=xx+.5;yy=yy+.5
    u=((b[1]-c[1])*(xx-c[0])+(c[0]-b[0])*(yy-c[1]))/den
    v=((c[1]-a[1])*(xx-c[0])+(a[0]-c[0])*(yy-c[1]))/den;w=1-u-v
    mask=(u>=0)&(v>=0)&(w>=0)
    col=u[...,None]*colors[0]+v[...,None]*colors[1]+w[...,None]*colors[2]
    frame[lo[1]:hi[1]+1,lo[0]:hi[0]+1]+=col[...,:3]*col[...,3:]*mask[...,None]
for index,(file,title) in enumerate(scenes):
    verts=np.array(json.loads((data/(file+'.json')).read_text()))
    frame=np.full((420,700,3),[.025,.036,.065],dtype=float)
    for q in verts.reshape(-1,4,7):
        xy=np.column_stack([350+q[:,0]*56,340-q[:,1]*56])
        triangle(frame,xy[[0,1,2]],q[[0,1,2],3:]);triangle(frame,xy[[0,2,3]],q[[0,2,3],3:])
    img=Image.fromarray((np.clip(frame,0,1)*255).astype('uint8'))
    d=ImageDraw.Draw(img);d.line((30,340,670,340),fill='#475267',width=1)
    d.text((18,15),title,font=font,fill='white')
    x=index%3*700;y=index//3*470;canvas.paste(img,(x,y))
    ImageDraw.Draw(canvas).text((x+18,y+428),'实际几何的离线预览 · 非游戏截图',font=small,fill='#9ba9bd')
out=Path(__file__).resolve().parent/'effects-preview-test9.png';canvas.save(out)
print(out)
