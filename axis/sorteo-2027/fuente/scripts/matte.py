import sys,cv2,numpy as np,onnxruntime as ort,subprocess,time
n=sys.argv[1]; so=ort.SessionOptions(); so.intra_op_num_threads=1; so.inter_op_num_threads=1
s=ort.InferenceSession("model/rvm.onnx",so,providers=["CPUExecutionProvider"])
W,H=720,1280
p=subprocess.Popen(["ffmpeg","-v","error","-threads","1","-i",f"work/{n}.mkv","-vf",f"scale={W}:{H}:flags=area,format=rgb24","-f","rawvideo","-"],stdout=subprocess.PIPE)
o=subprocess.Popen(["ffmpeg","-v","error","-y","-f","rawvideo","-pix_fmt","gray","-s",f"{W}x{H}","-r","30","-i","-","-c:v","ffv1",f"work/{n}_a.mkv"],stdin=subprocess.PIPE)
r=[np.zeros((1,1,1,1),np.float32)]*4; dr=np.array([.375],np.float32); k=0; t=time.time(); first=True
while True:
    b=p.stdout.read(W*H*3)
    if len(b)<W*H*3: break
    x=(np.frombuffer(b,np.uint8).reshape(H,W,3).astype(np.float32)/255).transpose(2,0,1)[None]
    for _ in range(6 if first else 1):   # calienta la memoria recurrente
        fgr,pha,*r=s.run(None,{"src":x,"r1i":r[0],"r2i":r[1],"r3i":r[2],"r4i":r[3],"downsample_ratio":dr})
    first=False
    o.stdin.write((np.clip(pha[0,0],0,1)*255).astype(np.uint8).tobytes()); k+=1
o.stdin.close(); o.wait(); print(n,k,f"{time.time()-t:.0f}s")
