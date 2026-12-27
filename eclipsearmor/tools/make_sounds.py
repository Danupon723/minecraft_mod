import sys, numpy as np, soundfile as sf
SR=44100;rng=np.random.default_rng(5)
T=lambda d:np.arange(int(SR*d))/SR
def noise(d,lo,hi,sweep=None):
    n=int(SR*d);x=rng.standard_normal(n)
    def band(l,h):
        f=np.fft.rfftfreq(n,1/SR);X=np.fft.rfft(x);g=np.exp(-((np.log2(np.maximum(f,1)/np.sqrt(l*h)))/(np.log2(h/l)/2+.1))**4);y=np.fft.irfft(X*g,n);return y/(y.std()+1e-9)
    a=band(lo,hi)
    if sweep:k=np.linspace(0,1,n);a=a*np.cos(k*np.pi/2)+band(*sweep)*np.sin(k*np.pi/2)
    return a*.3
def tone(d,f0,f1=None,h=((1,1),)):
    t=T(d);f=f0*(((f1 or f0)/f0)**(t/d));p=2*np.pi*np.cumsum(f)/SR;return sum(a*np.sin(p*m) for m,a in h)
def env(x,att,tau,hold=0):
    t=np.arange(len(x))/SR;return x*np.minimum(t/max(att,1e-4),1)*np.where(t<att+hold,1,np.exp(-(t-att-hold)/tau))
def mix(d,*ev):
    o=np.zeros(int(SR*d))
    for at,g,x in ev:
        i=int(at*SR);m=min(len(x),len(o)-i);o[i:i+m]+=g*x[:m]
    return o
def rev(x,mixa=.25,d=.9):
    n=int(SR*d);ir=rng.standard_normal(n)*np.exp(-np.arange(n)/SR/(d/5));ir/=np.sqrt((ir**2).sum());N=len(x)+n
    w=np.fft.irfft(np.fft.rfft(x,N)*np.fft.rfft(ir,N),N)[:len(x)];return x+mixa*w
bell=lambda d,f,tau:env(tone(d,f,h=((1,1),(2.76,.5),(5.4,.25))),.002,tau)
rocks=lambda n,a,b:[(rng.uniform(a,b),rng.uniform(.3,.8),env(noise(.12,rng.uniform(300,900),rng.uniform(1200,3500)),.001,.022)) for _ in range(n)]
bub=lambda n,a,b:[(rng.uniform(a,b),rng.uniform(.1,.3),env(tone(.09,(f:=rng.uniform(350,900)),f*1.9),.005,.03)) for _ in range(n)]
crk=lambda n,a,b:[(rng.uniform(a,b),rng.uniform(.2,.7),env(noise(.03,1500,7000),.0005,.005)) for _ in range(n)]
def gust(d,l,h,l2,h2):x=noise(d,l,h,(l2,h2));t=np.linspace(0,1,len(x));return x*np.sin(np.pi*t**.6)**1.5
S={}
S['earth_hit']=mix(.6,(0,1,env(tone(.3,130,55),.002,.07)),(0,.9,env(noise(.3,200,1500),.001,.05)),*rocks(9,.02,.3))
S['earth_shield']=mix(.9,(0,.8,env(noise(.5,120,700),.05,.12)),(.08,.5,bell(.8,392,.22)),(.12,.3,bell(.7,587,.2)),*rocks(6,0,.2))
S['water_hit']=mix(.7,(0,1,env(noise(.5,700,5000,(400,1800)),.004,.1)),(0,.4,env(tone(.2,220,90),.003,.05)),*bub(10,.08,.55))
S['wind_hit']=mix(.7,(0,1.3,gust(.6,500,2200,1200,5000)),(.05,.12,env(tone(.4,900,1500),.1,.1)))
S['wind_dodge']=mix(.5,(0,1.2,gust(.32,1500,7000,900,3500)),(.05,.12,bell(.4,1568,.1)))
S['fire_hit']=mix(.8,(0,1.2,env(noise(.7,250,2500,(120,800)),.015,.16)),(0,.6,env(tone(.25,110,50),.004,.07)),*crk(26,.03,.7))
S['eclipse_hit']=rev(mix(1.,(0,.7,env(tone(.6,240,70,((1,1),(1.5,.5),(2.02,.3))),.004,.16)),(0,.4,gust(.35,900,4500,300,1500)),(.03,.18,bell(.8,622,.2))),.5)
S['earth_skill']=mix(2.,(0,.7,env(noise(1.8,30,140),.1,.45,.3)),*[(a,1,env(tone(.4,95,38),.002,.12)) for a in(.05,.2,.33)],*[(a,.8,env(noise(.3,200,1600),.001,.07)) for a in(.05,.2,.33)],*rocks(30,.05,1.4))
S['water_skill']=mix(2.2,(0,1.5,gust(1.9,120,900,500,5000)),(.35,.7,env(tone(.8,90,42),.05,.25)),(.5,.8,env(noise(1.4,900,6000,(400,2500)),.08,.35)),*bub(26,.7,2.))
w=T(2.2);S['wind_skill']=mix(2.2,(0,1.5,gust(2.1,250,1200,900,4500)*(.65+.35*np.sin(2*np.pi*np.cumsum(3+4*w[:int(SR*2.1)])/SR))),(.2,.13,env(tone(1.6,350,1100),.5,.4)),(1.1,.9,gust(.9,600,3000,1800,8000)))
S['fire_skill']=mix(2.,(0,.6,gust(.3,300,1500,900,5000)),(.16,1.3,env(tone(1.,85,30),.003,.28)),(.16,1.3,env(noise(1.7,80,2200,(60,500)),.004,.38)),*crk(60,.25,1.8))
S['eclipse_skill']=rev(mix(2.2,(0,.9,env(tone(1.8,55,41,((1,1),(2,.5),(3.01,.25))),.3,.5)),(0,.6,gust(1.,2500,8000,200,900)),(.42,.22,bell(1.6,466,.5)),(.46,.17,bell(1.6,554,.5)),(.5,.13,bell(1.6,699,.5))),.7,1.6)
S['set_equip']=rev(mix(1.1,(0,.7,env(noise(.2,900,5000),.001,.03)),(0,.5,bell(1.,523,.25)),(.09,.4,bell(1.,784,.25)),(.18,.35,bell(.9,1047,.25))),.3)
for k,x in S.items():
    x=np.tanh(x/np.abs(x).max()*1.5);n=int(.04*SR);x[-n:]*=np.linspace(1,0,n);x*=.85/np.abs(x).max()
    p=sys.argv[1]+'/'+k+'.ogg';sf.write(p,x.astype('float32'),SR,format='OGG',subtype='VORBIS')
    b,r=sf.read(p);pk=np.abs(b).max()
    if pk>1:sf.write(p,(x*.95/pk).astype('float32'),SR,format='OGG',subtype='VORBIS')  # encoding overshoot would clip
    b,r=sf.read(p);print(k,round(len(b)/r,2),'s peak',round(float(abs(b).max()),2),'rms',round(float(b.std()),2))
