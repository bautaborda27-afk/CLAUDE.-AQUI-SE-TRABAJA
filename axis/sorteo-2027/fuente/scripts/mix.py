import json,subprocess,sys
d=json.load(open("work/sfx.json"))
# nivel pico buscado por tipo (dBFS): suaves, debajo de la voz
F={"whoosh":("work/whoosh.wav",19.5-25),"shimmer":("work/shimmer.wav",31.2-24),"tick":("work/tick.wav",25.1-27),"ding":("work/ding.wav",3-25),"pop1":("work/pop1.wav",-22)}
subprocess.run(["ffmpeg","-v","error","-y","-f","lavfi","-i","anoisesrc=d=1.1:c=pink:r=48000:a=0.9:seed=3","-af","highpass=f=900,lowpass=f=5200,afade=t=in:d=0.02,afade=t=out:st=0.04:d=1.0:curve=exp,volume=2dB","-ac","2","work/pop1.wav"],check=True)
subprocess.run(["ffmpeg","-v","error","-y","-f","lavfi","-i","aevalsrc='0.42*sin(2*PI*1318.5*t)*exp(-5*t)+0.2*sin(2*PI*2637*t)*exp(-8*t)+0.3*gte(t,0.09)*sin(2*PI*1975.5*(t-0.09))*exp(-5*(t-0.09))':d=1:s=48000","-af","afade=t=in:d=0.004,afade=t=out:st=0.8:d=0.2","-ac","2","work/ding.wav"],check=True)
def mk(music,out):
    ins=["-i","work/voz.wav"]+(["-i","work/musica.wav"] if music else []); n0=2 if music else 1; fl=[];lb=[]
    for k,(n,t,g) in enumerate(sorted(d["sfx"],key=lambda x:x[1])):
        p,v=F[n]; ins+=["-i",p]; ms=int(max(0,t)*1000); fl.append(f"[{k+n0}]aresample=48000,aformat=channel_layouts=stereo,volume={v+g:.1f}dB,adelay={ms}|{ms}[s{k}]"); lb.append(f"[s{k}]")
    fl.append(f"[0]volume='1+0.5*clip((t-1.5)/0.15,0,1)*clip((3.42-t)/0.12,0,1)':eval=frame,apad[v0];[v0]{'[1]' if music else ''}{''.join(lb)}amix=inputs={len(lb)+n0}:normalize=0:duration=longest,atrim=0:{d['dur']:.4f},alimiter=limit=0.89:level=0[m]")
    subprocess.run(["ffmpeg","-v","error","-y",*ins,"-filter_complex",";".join(fl),"-map","[m]","-ar","48000","-ac","2",out+"_pre.wav"],check=True)
    r=subprocess.run(["ffmpeg","-hide_banner","-i",out+"_pre.wav","-af","loudnorm=I=-14:TP=-1.5:LRA=9:print_format=json","-f","null","-"],capture_output=True,text=True).stderr; j=json.loads(r[r.rindex("{"):])
    subprocess.run(["ffmpeg","-v","error","-y","-i",out+"_pre.wav","-af",f"loudnorm=I=-14:TP=-1.5:LRA=9:measured_I={j['input_i']}:measured_TP={j['input_tp']}:measured_LRA={j['input_lra']}:measured_thresh={j['input_thresh']}:offset={j['target_offset']}:linear=true,aresample=48000,afade=t=out:st={d['dur']-.5}:d=0.5","-ac","2",out+".wav"],check=True)
mk(True,"work/mix"); mk(False,"work/mix_sin")
subprocess.run(["ffmpeg","-v","error","-y","-i","work/mix.wav","-c:a","aac","-b:a","256k","edit/assets/mix.m4a"],check=True)
