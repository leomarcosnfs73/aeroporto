"""Recorta os áudios originais (enviados pelo usuário, pasta Downloads/LCS Video Downloader) em loops mono para o mod.

Antes, decodifique cada mp3 para float mono 44,1 kHz na pasta de trabalho:
  ffmpeg -i "Helicopeto Flying Song.mp3"         -vn -ac 1 -ar 44100 -f f32le h1.raw
  ffmpeg -i "Start Helicopter Song.mp3"          -vn -ac 1 -ar 44100 -f f32le h2.raw
  ffmpeg -i "Som Drone.mp3"                      -vn -ac 1 -ar 44100 -f f32le h3.raw
  ffmpeg -i "Cessna_172_Sound Monomotor.mp3"     -vn -ac 1 -ar 44100 -f f32le h4.raw
Rode este script ali e converta os .wav:  ffmpeg -i X.wav -c:a libvorbis -q:a 5 X.ogg
Depois copie os .ogg para src/main/resources/assets/aeroporto/sounds/.
Desligamento do helicóptero (Helicopter_Landing_-_Sound_Effect.mp3): 21,25–46,5 s (depois do toque no chão),
volume do começo igualado ao loop do rotor.
Alarme de overspeed (737_Overspeed_alarm.mp3 -> h5.raw): o "clacker" repete a cada ~0,61 s; loop de 4 ciclos
(0,60–3,04 s) com 30 ms de fade cruzado.
Alarme de estol (Airbus_A320_A330_Stall_Warning_Alarm.mp3): um ciclo de 3,80 a 6,69 s, cortado nos silêncios.
Trechos: avião 44–53 s do Cessna; rotor 5–35 s (o arquivo se repete a cada 30 s); drone 2–9 s; partida 33–41,3 s.
"""
import array, math, wave, struct
SR=44100
def load(i): return array.array('f', open(f'h{i}.raw','rb').read())
def seg(a,t0,t1): return a[int(t0*SR):int(t1*SR)]
def loop(a, t0, t1, xf):
    """[t0, t1) vira um loop: o trecho [t1, t1+xf) entra por cima do começo com fade cruzado."""
    body=list(seg(a,t0,t1)); tail=seg(a,t1,t1+xf); n=len(tail)
    for k in range(n):
        w=k/n; w_in=math.sin(w*math.pi/2); w_out=math.cos(w*math.pi/2)
        body[k]=body[k]*w_in+tail[k]*w_out
    return body
def fade(x, fin=0.0, fout=0.0):
    x=list(x); n=int(fin*SR); m=int(fout*SR)
    for k in range(n): x[k]*=k/n
    for k in range(m): x[-1-k]*=k/m
    return x
def norm(x, rms_db=-17.0, peak_db=-1.0):
    rms=math.sqrt(sum(v*v for v in x)/len(x)); pk=max(abs(v) for v in x)
    g=min(10**(rms_db/20)/rms, 10**(peak_db/20)/pk)
    return [v*g for v in x], g
def save(name, x):
    w=wave.open(name+'.wav','wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
    w.writeframes(b''.join(struct.pack('<h', max(-32767,min(32767,int(v*32767)))) for v in x)); w.close()
heli, start, drone, cessna = load(1), load(2), load(3), load(4)
out = {
 'plane_engine': loop(cessna, 44.0, 53.0, 1.0),
 'helicopter_rotor': loop(heli, 5.0, 35.0, 1.0),
 'drone_rotor': loop(drone, 2.0, 9.0, 1.0),
}
for k,v in out.items():
    v,g=norm(v); save(k,v); print(k, f'{len(v)/SR:.1f}s ganho {20*math.log10(g):+.1f} dB')
# partida: mesmo ganho do loop do helicóptero para emendar sem pulo de volume
hv,g=norm(out['helicopter_rotor'])
st=[s*g for s in fade(seg(start,33.0,41.3), 0.6, 0.15)]
pk=max(abs(v) for v in st)
if pk>0.89: st=[v*0.89/pk for v in st]
save('helicopter_start', st); print('helicopter_start', f'{len(st)/SR:.1f}s')

# alarme de overspeed (só roda se h5.raw existir)
import os
if os.path.exists('h5.raw'):
    ov,g=norm(loop(load(5), 0.60, 3.04, 0.03)); save('overspeed_warning', ov)
    print('overspeed_warning', f'{len(ov)/SR:.2f}s ganho {20*math.log10(g):+.1f} dB')
