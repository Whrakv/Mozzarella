"""Editable vanilla Minecraft / Blockbench model and audio sources. Python: Pillow, NumPy, SciPy, PyAV."""
from pathlib import Path
import json, uuid, base64, shutil, sys
from fractions import Fraction
import numpy as np
from PIL import Image, ImageDraw
from scipy.io import wavfile
import av

HERE=Path(__file__).resolve().parent
ASSETS=HERE.parents[1]/'src/main/resources/assets/mozzarella'
def write_json(path, data):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf8')

def mono(path):
    rate,data=wavfile.read(path)
    if np.issubdtype(data.dtype,np.integer): data=data.astype(np.float32)/np.iinfo(data.dtype).max
    if data.ndim==2: data=data.mean(axis=1)
    return rate,np.asarray(data,dtype=np.float32)

def ogg(path,rate,samples):
    path.parent.mkdir(parents=True,exist_ok=True)
    with av.open(str(path),'w',format='ogg') as out:
        stream=out.add_stream('libvorbis',rate=rate)
        stream.layout='mono';stream.bit_rate=112000
        for pos in range(0,len(samples),1024):
            frame=av.AudioFrame.from_ndarray(np.ascontiguousarray(samples[pos:pos+1024].reshape(1,-1)),format='fltp',layout='mono')
            frame.sample_rate=rate;frame.pts=pos;frame.time_base=Fraction(1,rate)
            for packet in stream.encode(frame): out.mux(packet)
        for packet in stream.encode(): out.mux(packet)

sound_dir=ASSETS/'sounds/rien'
def export_music():
    if not (HERE/'audio/SAIKAI.wav').exists():
        raise FileNotFoundError('SAIKAI source not present; music has not been exported.')
    rate,music=mono(HERE/'audio/SAIKAI.wav')
    # Same 40-second window, shifted 0.3 seconds earlier; gain is 70% of test.7.
    start=round(77.7*rate)
    clip=music[start:start+40*rate].copy()*np.float32(.7)
    assert len(clip)==40*rate
    fade=int(.015*rate);clip[:fade]*=np.linspace(0,1,fade);clip[-fade:]*=np.linspace(1,0,fade)
    ogg(sound_dir/'saikai.ogg',rate,clip)
    print('SAIKAI exported: 77.700-117.700 seconds, 40 seconds, gain 0.70.')

if '--music-only' in sys.argv:
    export_music()
    sys.exit(0)

from build_models import build_models
build_models()

rate,wind=mono(HERE/'audio/indexfather_3_6-1.wav')
from scipy.signal import resample
windup=resample(wind[:int(rate*.55)],int(rate*.44)).astype(np.float32)
fade=int(rate*.04);windup[-fade:]*=np.linspace(1,0,fade)
ogg(sound_dir/'windup.ogg',rate,windup)
segment=wind[int(rate*.22):int(rate*.78)].copy()
fade=min(int(rate*.06),len(segment)//4)
# Crossfade a circular segment, with its splice at the loop boundary.
mix=np.linspace(0,1,fade,dtype=np.float32)
loop=np.concatenate([segment[fade:-fade],segment[-fade:]*(1-mix)+segment[:fade]*mix])
# Periodic resampling preserves the circular crossfade while raising playback speed 25%.
loop=resample(loop,int(len(loop)/1.25)).astype(np.float32)
ogg(sound_dir/'charge_loop.ogg',rate,loop)
rate,slash=mono(HERE/'audio/indexfather_3_6-2.wav');ogg(sound_dir/'slash.ogg',rate,slash)
if (HERE/'audio/SAIKAI.wav').exists():
    export_music()
else: print('SAIKAI source not present; music has not been exported.')

skin_dir=ASSETS/'textures/entity/rien';skin_dir.mkdir(parents=True,exist_ok=True)
if (HERE/'rien_littleskin_782854.png').exists(): shutil.copy2(HERE/'rien_littleskin_782854.png',skin_dir/'rien.png')
print('Model and audio exports complete.')
