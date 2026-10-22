"""Three views of actual runtime mesh data; not an in-game screenshot."""
from pathlib import Path
import json, math
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageColor
from build_models import PALETTE

root=Path(__file__).resolve().parent
data=json.loads((root/'models/rien_scythe.json').read_text('utf8'))
vertices=np.array(data['vertices'])-np.array([8,8,8])
canvas=Image.new('RGB',(1500,960),'#59616b');draw=ImageDraw.Draw(canvas)
font=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',24)
small=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',18)
light=np.array([-.45,.65,.8]);light/=np.linalg.norm(light)
for col,(angle,title) in enumerate([(0,'正面 · 原作弯刃轮廓'),(52,'斜面 · 刃脊、套筒、分叉'),(90,'侧面 · 楔形刃口与实体杆柄')]):
    a=math.radians(angle)
    rot=np.array([[math.cos(a),0,math.sin(a)],[0,1,0],[-math.sin(a),0,math.cos(a)]])
    v=vertices@rot.T;mid=(v.min(0)+v.max(0))/2
    screen=(v-mid)*12;screen[:,0]+=col*500+250;screen[:,1]=470-screen[:,1]
    for f in sorted(data['faces'],key=lambda f:np.mean(v[f['v'],2])):
        points=v[f['v']];normal=np.cross(points[1]-points[0],points[2]-points[0])
        norm=np.linalg.norm(normal)
        if norm<1e-9:continue
        normal/=norm
        if normal[2]<0:normal=-normal
        shade=.55+.65*max(0,np.dot(normal,light))
        color=tuple(min(255,round(c*shade)) for c in ImageColor.getrgb(PALETTE[f['material']]))
        draw.polygon([tuple(screen[i,:2]) for i in f['v']],fill=color)
    draw.text((col*500+25,25),title,font=font,fill='white')
draw.text((30,905),'实际网格结构预览 · 三视图使用相同比例 · 非游戏截图',font=small,fill='white')
canvas.save(root/'scythe-structure-preview.png')
print(root/'scythe-structure-preview.png')
