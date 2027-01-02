exec(open('/tmp/s4head.py').read()) if False else None
import subprocess, re, time, os, glob
P='io.github.rizkyycell.podsmanager'; A='io.github.rizkyycell.podsmanager'
os.makedirs('hasil',exist_ok=True); out=open('hasil/log.txt','w')
def sh(c):
    try: r=subprocess.run(c,shell=True,capture_output=True,text=True,timeout=120); return r.stdout+r.stderr
    except Exception as e: return str(e)
def note(*a): print(*a,flush=True); print(*a,file=out,flush=True)
def dump():
    for _ in range(4):
        sh('adb shell uiautomator dump /sdcard/u.xml'); x=sh('adb shell cat /sdcard/u.xml')
        if '<node' in x: return x
        time.sleep(1)
    return ''
def find(t,last=False):
    m=re.findall(r'(?:text|content-desc)="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"'%re.escape(t),dump())
    if not m: return None
    a=list(map(int,m[-1 if last else 0])); return (a[0]+a[2])//2,(a[1]+a[3])//2
def tap(t,last=False,n=18):
    for i in range(n):
        p=find(t,last)
        if p and (p[1]<2010 or last or n==1):
            sh(f'adb shell input tap {p[0]} {p[1]}'); time.sleep(1.4); return True
        sh('adb shell input swipe 540 1600 540 900 400' if i<n//2 else 'adb shell input swipe 540 900 540 1900 300'); time.sleep(.6)
    note('TIDAK ADA',t); return False
n=0
def shot(name):
    global n; n+=1
    subprocess.run(f'adb exec-out screencap -p > hasil/{n:02d}_{name}.png',shell=True)
    if not sh(f'adb shell pidof {P}').strip(): note('PROSES MATI di',name)
def down(k=1):
    for _ in range(k): sh('adb shell input swipe 540 1700 540 700 450'); time.sleep(.8)
def back(): sh('adb shell input keyevent KEYCODE_BACK'); time.sleep(1.2)
note(sh('adb install -r -g '+glob.glob('app/build/outputs/apk/release/*.apk')[0]))
sh(f'adb shell appops set {P} SYSTEM_ALERT_WINDOW allow'); sh('adb shell svc bluetooth enable'); sh('adb logcat -c'); sh('adb shell cmd uimode night yes')
def start(): sh(f'adb shell am start -W -n {P}/{A}.MainActivity'); time.sleep(4)
def put(name,body,path):
    open('/tmp/x','wb').write(body if isinstance(body,bytes) else body.encode()); sh('adb push /tmp/x /data/local/tmp/x')
    D=f'/data/data/{P}'; d=os.path.dirname(path)
    sh(f'adb shell "mkdir -p {D}/{d}; cp /data/local/tmp/x {D}/{path}; chown -R \\$(stat -c %u:%g {D}) {D}/{d}; restorecon -R {D}/{d}"')
H="<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>%s</map>"
TUT="true"
def prefs(lang,extra=''): put('settings',H%(f'<boolean name="onboarded" value="true"/><string name="language">{lang}</string><boolean name="tutorial" value="{TUT}"/><boolean name="buttonsOn" value="true"/>'+extra),'shared_prefs/settings.xml')

sh('adb shell settings put global hide_error_dialogs 1'); sh('adb root'); time.sleep(5)
TUT="true"
def snap(): now=int(time.time()*1000); put('snap',H%f'<string name="name">M8 Pro ANC</string><string name="address">AA:BB</string><string name="kind">TWS</string><int name="left" value="90"/><int name="right" value="60"/><int name="case" value="100"/><int name="single" value="-1"/><long name="updatedAt" value="{now}"/><long name="caseSeenAt" value="{now}"/>','shared_prefs/snapshot.xml')
start(); sh(f'adb shell am force-stop {P}'); sh(f'adb shell rm /data/data/{P}/shared_prefs/revive.xml'); snap(); put('i',open('foto.jpg','rb').read(),'files/popup_image')
sh(f'adb shell dumpsys deviceidle whitelist +{P}')
OFF='<boolean name="intro" value="false"/>'; W='<boolean name="swapSides" value="true"/>'
def uji(k=8): return '\n'.join(sh('adb logcat -d -s UJI:I').strip().split('\n')[-k:])
def clear(): sh('adb logcat -c')
def cfg(k): return sh(f'adb shell cat /data/data/{P}/shared_prefs/settings.xml | grep -E "{k}"')
def alive(): return sh(f'adb shell pidof {P}').strip()+' | '+sh(f'adb shell dumpsys activity services {P} | grep -c "ServiceRecord.*PodsService"').strip()
def vol(): return sh('adb shell cmd media_session volume --stream 3 --get').strip().split('\n')[-1]

prefs('id',OFF+W); start()
for _ in range(3):
    if find('Wait'): tap('Wait',n=1); time.sleep(4)
tab=lambda t: tap(t,last=True,n=1)
L=lambda: note('NAV',bool(find('Tampilkan menu')),'CARI',find('Cari fitur dan setelan'))


def go(extra=''):
    sh(f'adb shell am force-stop {P}'); snap(); prefs('id',OFF+W.replace('true','false')+extra); start()
K=lambda v:f'<string name="look">{v}</string>'
go(K('MINI')+'<string name="art">BLACK</string>'); shot('home_hitam')
go(K('MINI')); tab('Pengaturan'); time.sleep(1); tap('Perangkat'); time.sleep(1.5); 
for i in range(4):
    if find('Kalung leher'): break
    down(1)
shot('kisi'); tap('TWS bulat',n=1); time.sleep(1); note('LOOK',cfg('"look"|customName')); shot('kisi2'); tap('MINIBEST M8 Pro ANC',n=1); time.sleep(1); note('LOOK',cfg('"look"|customName'))
sh('adb push earbud.jpg /sdcard/Pictures/e.jpg; adb shell content call --method scan_volume --uri content://media --arg external_primary'); time.sleep(4)
tap('Earbud kanan'); x=dump()
m=re.search(r'text="Earbud kanan".*?text="Pilih"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x,re.S)
def pilih(nm):
    x=dump(); i=x.find('text="%s"'%nm); m=re.search(r'text="Pilih"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x[i:]); a=list(map(int,m.groups())); sh(f'adb shell input tap {(a[0]+a[2])//2} {(a[1]+a[3])//2}'); time.sleep(4)
pilih('Earbud kanan'); g=re.findall(r'content-desc="Photo taken[^"]*"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',dump()); note('FOTO',len(g))
a=list(map(int,g[0])); sh(f'adb shell input tap {(a[0]+a[2])//2} {(a[1]+a[3])//2}'); time.sleep(3); shot('studio_proses')
for i in range(14):
    time.sleep(6)
    if not find('Menghapus latar'): break
note('DETIK',3+6*(i+1)); shot('studio_hasil'); note(sh('adb logcat -d | grep -iE "hapus latar|mlkit|subject" | tail -12'))
sh('adb shell input swipe 400 700 680 700 600'); time.sleep(1); shot('kuas'); 
def alat(t):
    if not tap(t,n=1): note('tak ada',t)
alat('Hapus latar') if False else None
tap('Batalkan',n=1); shot('batal'); tap('Cermin',n=1); shot('cermin'); tap('Batalkan',n=1); tap('Potong',n=1); shot('potong'); tap('Batal',n=1); tap('Hapus latar',n=1); time.sleep(32); shot('ulang'); note(sh('adb logcat -d | grep -iE "segmentation" | tail -6'))
tap('Pakai',last=True,n=1); time.sleep(3); shot('terpakai'); note(sh(f'adb shell ls -la /data/data/{P}/files'))
tap('Buat'); time.sleep(3); shot('sisi'); note(cfg('sticker'),sh(f'adb shell ls -la /data/data/{P}/files'))
back(); tab('Beranda'); time.sleep(1.5); sh('adb shell input swipe 540 700 540 1900 200'); time.sleep(1); shot('home_sendiri')
tab('Muncul'); time.sleep(1); tap('Coba popup'); time.sleep(3); shot('popup_sendiri'); time.sleep(6)
tab('Pengaturan'); time.sleep(1)
sh(f'adb shell am force-stop {P}'); prefs('id',OFF+'<string name="popupStyle">COMPACT</string>'+K('ROUND')+'<boolean name="popupSpin" value="true"/>'); start(); shot('bulat_lagi')
sh('adb shell cmd uimode night no'); go(K('MINI')); shot('terang')
note('CRASH',sh('adb logcat -d -b crash | grep -c FATAL').strip()); note(sh('adb logcat -d -b crash | tail -40')[:3000])
