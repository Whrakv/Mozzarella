"""Render mesh structure for review; this is not an in-game screenshot."""
from pathlib import Path
import json, math
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from build_models import PALETTE

root=Path(__file__).resolve().parent
canvas=Image.new('RGB',(1500,860),'#30343b');draw=ImageDraw.Draw(canvas)
font=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',26)
small=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',18)
for col,(name,title) in enumerate([('staff','神谕终端[双蛇杖]'),('scythe','镰刀'),('spoon','叉勺')]):
    data=json.loads((root/f'models/rien_{name}.json').read_text('utf-8'));v=np.array(data['vertices'])
    a=math.radians(-12);rot=np.array([[math.cos(a),0,math.sin(a)],[0,1,0],[-math.sin(a),0,math.cos(a)]])
    v=v@rot.T;mi=v.min(0);ma=v.max(0);scale=min(410/(ma[0]-mi[0]),670/(ma[1]-mi[1]));center=(mi+ma)/2
    verts=(v-center)*scale;verts[:,0]+=col*500+250;verts[:,1]=425-verts[:,1]
    for f in sorted(data['faces'],key=lambda f:np.mean(v[f['v'],2])):
        pts=[tuple(verts[i,:2]) for i in f['v']];draw.polygon(pts,fill=PALETTE[f['material']])
    draw.text((col*500+30,25),title,font=font,fill='white')
    draw.text((col*500+30,800),'模型结构预览 · 非游戏截图',font=small,fill='#b8bdc7')
canvas.save(root/'models-preview.png')
print(root/'models-preview.png')
