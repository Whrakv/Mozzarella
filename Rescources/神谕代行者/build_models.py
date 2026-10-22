"""Editable 3-D meshes traced from the supplied terminal and original scythe references.
Requires NumPy, Pillow, OpenCV, Shapely. Runtime meshes do not require any Python library.
"""
from pathlib import Path
import json, math, uuid, base64, shutil
import numpy as np
import cv2
from PIL import Image, ImageDraw
from shapely.geometry import Polygon, Point, box
from shapely.geometry.polygon import orient
from shapely import constrained_delaunay_triangles

HERE = Path(__file__).resolve().parent
ASSETS = HERE.parents[1] / 'src/main/resources/assets/mozzarella'
PALETTE = ['#17191c','#323538','#817044','#bca469','#e6dfc4','#e4e4dc','#94948d','#b9bbb5',
           '#646a6b','#090b0d','#807b6d','#fff9dc','#777e7d','#32393b','#ced0c8','#f0efe5']

def save(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=2)+'\n', encoding='utf8')

class Mesh:
    def __init__(self): self.vertices=[]; self.faces=[]
    def face(self, points, material):
        ids=list(range(len(self.vertices),len(self.vertices)+len(points)))
        self.vertices.extend([[round(float(v),5) for v in p] for p in points])
        self.faces.append({'v':ids,'material':material})
    def prism(self, poly, z, depth, material=0, edge=8, outward=False):
        if not poly.is_valid: poly=poly.buffer(0)
        if outward:poly=orient(poly,sign=1)
        for triangle in constrained_delaunay_triangles(poly).geoms:
            pts=list((orient(triangle,sign=1) if outward else triangle).exterior.coords)[:3]
            self.face([(x,y,z+depth/2) for x,y in pts],material)
            self.face([(x,y,z-depth/2) for x,y in pts[::-1]],material)
        for ring in [poly.exterior,*poly.interiors]:
            coords=list(ring.coords)
            for a,b in zip(coords,coords[1:]):
                self.face([(a[0],a[1],z-depth/2),(b[0],b[1],z-depth/2),
                           (b[0],b[1],z+depth/2),(a[0],a[1],z+depth/2)],edge)
    def tube(self,a,b,radius,material=0,sides=10,other=None):
        a=np.array(a,float); b=np.array(b,float); direction=b-a;direction/=np.linalg.norm(direction)
        ref=np.array([0,0,1.]) if abs(direction[2])<.9 else np.array([1.,0,0])
        u=np.cross(direction,ref);u/=np.linalg.norm(u);v=np.cross(direction,u)
        ra=[];rb=[]
        for i in range(sides):
            t=i*math.tau/sides;delta=u*math.cos(t)+v*math.sin(t)
            ra.append(a+delta*radius);rb.append(b+delta*(radius if other is None else other))
        for i in range(sides):
            j=(i+1)%sides
            self.face([ra[i],ra[j],rb[j],rb[i]],material if i%3 else max(0,material-1))
            self.face([a,ra[j],ra[i]],material);self.face([b,rb[i],rb[j]],material)
    def link(self,center,rx,ry,turn=0,material=3,tangent=None):
        c=np.array(center,float)
        tangent=np.array([0,1,0] if tangent is None else tangent,float)
        tangent/=np.linalg.norm(tangent)
        cross=np.cross(tangent,[0,0,1.]);cross/=np.linalg.norm(cross)
        side=cross*math.cos(turn)+np.array([0,0,1.])*math.sin(turn)
        pts=[]
        for i in range(12):
            t=i*math.tau/12; x=rx*math.cos(t)
            pts.append(c+side*x+tangent*ry*math.sin(t))
        for a,b in zip(pts,pts[1:]+pts[:1]):self.tube(a,b,.075,material,5)

def terminal(mesh,a=(8,0,8),b=(8,18,8),chain=True):
    a=np.array(a,float);b=np.array(b,float);v=b-a;length=np.linalg.norm(v);n=v/length
    mesh.tube(a,b,.63,4,12)
    # Ivory barrel, two ferrules and fine dark seams; no invented flask or blue window.
    ferrule=length*2.35/18
    for distance in [0,ferrule,length-ferrule,length-.35]:
        mesh.tube(a+n*distance,a+n*(distance+.35),.79,3,12)
    for distance in [ferrule-.2,length-ferrule-.2]:
        mesh.tube(a+n*distance,a+n*(distance+.16),.76,9,12)
    if chain:
        side=np.cross(n,[0,0,1.]);side/=np.linalg.norm(side)
        count=max(5,round(length*4/3)+1)
        bow=length*4/18
        for i in range(count):
            t=i/(count-1);center=a+v*(.14+.72*t)+side*(.67+math.sin(math.pi*t)*bow)
            tangent=v*.72+side*math.pi*bow*math.cos(math.pi*t)
            mesh.link(center,.30,.54,math.pi/2 if i%2 else 0,tangent=tangent)

def scythe():
    mesh=Mesh()
    ref=np.array(Image.open(HERE/'reference/scythe-icon.png').convert('RGB'))
    # Use the original game's contour as geometry; the source bitmap is never recoloured or repackaged as a texture.
    mask=np.uint8((ref.max(axis=2)<135))*255
    contours,hierarchy=cv2.findContours(mask,cv2.RETR_CCOMP,cv2.CHAIN_APPROX_SIMPLE)
    largest=max(range(len(contours)),key=lambda i:cv2.contourArea(contours[i]))
    def points(c):
        return [(8+(float(x)-56)*.37,-15+(119-float(y))*.40)
                for [[x,y]] in cv2.approxPolyDP(c,.58,True)]
    # Retain the reference's crescent head, not its flat handle silhouette.
    silhouette=Polygon(points(contours[largest])).buffer(0)
    blade=silhouette.intersection(box(-100,12.5,100,100))
    blade=max(blade.geoms,key=lambda p:p.area) if blade.geom_type!='Polygon' else blade
    blade=orient(Polygon(blade.exterior),sign=1)
    bevel=.65;half_depth=1.10;edge_depth=.06
    core=blade.buffer(-bevel,join_style=2)
    for part in ([core] if core.geom_type=='Polygon' else list(core.geoms)):
        if not part.is_empty:mesh.prism(part,8,half_depth*2,0,0,outward=True)
    # Forged wedge: full-thickness blade spine/face taper continuously into a thin edge.
    band=blade.difference(core)
    for triangle in constrained_delaunay_triangles(band).geoms:
        pts=list(orient(triangle,sign=1).exterior.coords)[:3]
        depths=[edge_depth+(half_depth-edge_depth)*min(1,Point(x,y).distance(blade.boundary)/bevel)
                for x,y in pts]
        mesh.face([(x,y,8+d) for (x,y),d in zip(pts,depths)],1)
        mesh.face([(x,y,8-d) for (x,y),d in reversed(list(zip(pts,depths)))],1)
    coords=list(blade.exterior.coords)
    for a,b in zip(coords,coords[1:]):
        mesh.face([(a[0],a[1],8-edge_depth),(b[0],b[1],8-edge_depth),
                   (b[0],b[1],8+edge_depth),(a[0],a[1],8+edge_depth)],8)
    # Solid curved haft with round cross-sections. The grip lies at the existing hand pivot.
    shaft=[(14,-16,8.25),(11,-9,8.15),(9,-3,8),(7,4,8),(4,10,8),(.2,14.7,8),(-1.4,18,8)]
    for i,(a,b) in enumerate(zip(shaft,shaft[1:])):
        mesh.tube(a,b,.65+i*.025,0,12,other=.675+i*.025)
    mesh.tube(shaft[0],(15.1,-19,8.3),.65,0,12,other=.025)
    # Wrapped grip and collars, not a painted rectangle on the shaft.
    a=np.array(shaft[2]);b=np.array(shaft[3]);direction=(b-a)/np.linalg.norm(b-a)
    for t in np.linspace(.08,.92,8):
        center=a+(b-a)*t
        mesh.tube(center-direction*.11,center+direction*.11,.82,1,12)
    # Three-dimensional thorned forks project to both sides of the haft.
    for a,knee,tip in [
        ((11,-9,8.15),(8.8,-11,8.7),(10.4,-15.6,9)),
        ((9,-3,8),(5.7,-5.7,7),(5.9,-9.1,6.7)),
        ((7,4,8),(10.6,2.6,8.8),(12.4,4.8,9.5)),
        ((4,10,8),(.8,10.3,6.9),(-.7,13.1,6.5)),
    ]:
        mesh.tube(a,knee,.52,0,10,other=.30)
        mesh.tube(knee,tip,.30,0,10,other=.015)
    # A substantial socket joins the blade to the haft, with through-pins on both faces.
    mesh.tube((.7,14.2,8),(-1.4,18,8),1.05,1,12,other=1.25)
    for x,y in [(-.3,16.0),(-1.05,17.4)]:
        mesh.tube((x,y,6.65),(x,y,9.35),.23,8,10)
    return mesh

def spoon():
    mesh=Mesh()
    # Small silver-grey utensil: long thin flattened handle, shallow oval bowl and four short tines.
    handle=Polygon([(7.5,-1),(8.5,-1),(8.42,8.6),(8.3,10.8),(9,11.7),
                    (8,12.2),(7,11.7),(7.7,10.8),(7.58,8.6)])
    mesh.prism(handle,8,.32,7,6)
    bowl=Polygon([(6.0,15.1),(5.55,14.3),(5.6,13.2),(6.05,12.3),(7.0,11.6),
                  (8,11.35),(9,11.6),(9.95,12.3),(10.4,13.2),(10.45,14.3),(10,15.1)])
    # Dish curvature is modelled, rather than a rectangular block with a painted centre.
    ring=list(bowl.exterior.coords)[:-1];center=(8,13.25,7.94)
    for a,b in zip(ring,ring[1:]+ring[:1]):
        mesh.face([center,(a[0],a[1],8.38),(b[0],b[1],8.38)],7)
        mesh.face([(8,13.25,7.6),(b[0],b[1],8.05),(a[0],a[1],8.05)],6)
        mesh.face([(a[0],a[1],8.05),(b[0],b[1],8.05),(b[0],b[1],8.38),(a[0],a[1],8.38)],14)
    for i in range(4):
        x=6.12+i*1.1;tip=17.0 if i in (0,3) else 17.45
        mesh.prism(Polygon([(x-.34,14.9),(x+.34,14.9),(x+.2,tip),(x-.2,tip)]),8.18,.30,7,14)
    return mesh

def export(name,mesh,display):
    save(ASSETS/f'models/rien/{name}.json',{'vertices':mesh.vertices,'faces':mesh.faces})
    runtime={'parent':'minecraft:builtin/entity','gui_light':'side',
             'textures':{'particle':'mozzarella:item/rien/materials'},'display':display}
    save(ASSETS/f'models/item/rien_{name}.json',runtime)
    save(HERE/f'models/rien_{name}.json',{'vertices':mesh.vertices,'faces':mesh.faces,'display':display})
    verts={str(i):p for i,p in enumerate(mesh.vertices)}
    faces={}
    for i,face in enumerate(mesh.faces):
        x=(face['material']%4)*8+4;y=(face['material']//4)*8+4
        faces[str(i)]={'vertices':[str(v) for v in face['v']], 'uv':{str(v):[x,y] for v in face['v']},'texture':0}
    mid=str(uuid.uuid5(uuid.NAMESPACE_URL,'mozzarella:rien-mesh/'+name))
    save(HERE/f'models/rien_{name}.bbmodel',{
        'meta':{'format_version':'4.10','model_format':'free','box_uv':False},'name':'rien_'+name,
        'resolution':{'width':32,'height':32},'elements':[{'type':'mesh','name':name,'uuid':mid,
        'origin':[8,8,8],'vertices':verts,'faces':faces}],'outliner':[mid],
        'textures':[{'name':'materials.png','id':'0','width':32,'height':32,
        'source':'data:image/png;base64,'+base64.b64encode((HERE/'materials.png').read_bytes()).decode()}],
        'display':display})

def build_models():
    texture=Image.new('RGBA',(32,32));d=ImageDraw.Draw(texture)
    for i,c in enumerate(PALETTE):d.rectangle((i%4*8,i//4*8,i%4*8+7,i//4*8+7),fill=c)
    (ASSETS/'textures/item/rien').mkdir(parents=True,exist_ok=True)
    texture.save(HERE/'materials.png');texture.save(ASSETS/'textures/item/rien/materials.png')
    # Preserve the supplied Furioso PNG bytes; direct rendering keeps its 117:125 aspect ratio.
    furioso=HERE/'reference/furioso-user.png'
    if furioso.exists():
        shutil.copy2(furioso,ASSETS/'textures/item/rien/furioso.png')
        icon={'parent':'minecraft:builtin/entity','textures':{'particle':'mozzarella:item/rien/materials'},
              'display':{'gui':{'scale':[1.0,1.0,1.0]}}}
        save(ASSETS/'models/item/rien_furioso.json',icon);save(HERE/'models/rien_furioso.json',icon)
    display={
        'thirdperson_righthand':{'rotation':[0,-90,0],'translation':[0,1,0],'scale':[1,1,1]},
        'thirdperson_lefthand':{'rotation':[0,90,0],'translation':[0,1,0],'scale':[1,1,1]},
        'firstperson_righthand':{'rotation':[0,-70,12],'translation':[1,1,-1],'scale':[.8,.8,.8]},
        'firstperson_lefthand':{'rotation':[0,70,-12],'translation':[1,1,-1],'scale':[.8,.8,.8]},
        'gui':{'rotation':[0,0,-35],'translation':[0,0,0],'scale':[.72]*3},
        'ground':{'translation':[0,3,0],'scale':[.35]*3},'fixed':{'rotation':[0,180,0],'scale':[.7]*3}}
    # Shorten the rod from 18 to 9 units; barrel/ferrule diameter and chain wire stay unchanged.
    staff=Mesh();terminal(staff,(8,4.5,8),(8,13.5,8))
    export('staff',staff,display)
    spoon_display=json.loads(json.dumps(display));spoon_display['gui']['scale']=[.85]*3
    export('spoon',spoon(),spoon_display)
    sd=json.loads(json.dumps(display));sd['gui']={'rotation':[0,0,-12],'translation':[0,0,0],'scale':[.39]*3}
    sd['firstperson_righthand']['scale']=sd['firstperson_lefthand']['scale']=[.68]*3
    # Reverse the held blade so the open cutting edge faces away from the wielder.
    # Inventory previews retain their original readable silhouette.
    for context in ['thirdperson_righthand','thirdperson_lefthand','firstperson_righthand','firstperson_lefthand']:
        sd[context]['rotation'][1]=(sd[context]['rotation'][1]+360)%360-180
    export('scythe',scythe(),sd)
    for name,parent in {'knife':'starrailexpress:item/knife','revolver':'starrailexpress:item/revolver',
                        'grenade':'starrailexpress:item/grenade','shotgun':'noellesroles:item/short_shotgun'}.items():
        alias={'parent':parent}
        save(ASSETS/f'models/item/rien_{name}.json',alias);save(HERE/f'models/rien_{name}.json',alias)
    print('Generated 3 shaped meshes and 4 native model aliases.')

if __name__=='__main__':build_models()
