"""Exercise the release APK with a real Calendar Provider and launcher widget."""
import datetime
import re
import shlex
import subprocess
import time
import xml.etree.ElementTree as ET

APP = "tr.olgun.kalangun"
TITLE = "KalanGunWidgetTest"
TODAY = datetime.datetime.now(datetime.timezone.utc).date()
DAY = TODAY + datetime.timedelta(days=2)

def adb(*args):
    return subprocess.check_output(["adb", *args], text=True)

def shell(*args):
    return adb("shell", shlex.join(args))

def content(action, uri, fields):
    args = ["content", action, "--uri", uri]
    for item in fields:
        args.extend(["--bind", item])
    output = shell(*args)
    if "Exception" in output or "Error" in output:
        raise RuntimeError(output)

def tree():
    shell("uiautomator", "dump", "/sdcard/kalan-ui.xml")
    return list(ET.fromstring(shell("cat", "/sdcard/kalan-ui.xml")).iter("node"))

def find(predicate):
    last = []
    for _ in range(5):
        last = tree()
        matches = [node for node in last if predicate(node)]
        if matches:
            return matches[0]
        time.sleep(.5)
    raise AssertionError([(n.get("text"),n.get("content-desc"),n.get("resource-id")) for n in last])

def tap(node):
    x1,y1,x2,y2 = map(int, re.findall(r"\d+",node.get("bounds")))
    shell("input","tap",str((x1+x2)//2),str((y1+y2)//2))
    time.sleep(.6)

def select_day(day):
    tap(find(lambda n: n.get("text")==str(day.day)+" •"))

adb("root")
adb("wait-for-device")
shell("wm","size","1080x2200")
shell("wm","density","320")
base = "content://com.android.calendar"
account = "KalanGunWidgetTest"
sync = "?caller_is_syncadapter=true&account_name="+account+"&account_type=LOCAL"
content("insert",base+"/calendars"+sync,[
    "account_name:s:"+account,"account_type:s:LOCAL","name:s:"+account,
    "calendar_displayName:s:"+account,"visible:i:1","sync_events:i:1",
    "calendar_access_level:i:700","ownerAccount:s:"+account,"calendar_timezone:s:UTC"])
row = shell("content","query","--uri",base+"/calendars","--projection","_id","--where","name='"+account+"'")
cal = re.search(r"_id=(\d+)",row).group(1)
start = int(datetime.datetime.combine(DAY,datetime.time.min,datetime.timezone.utc).timestamp()*1000)
content("insert",base+"/events",["calendar_id:i:"+cal,"title:s:TakvimKontrol",
    "dtstart:l:"+str(start),"dtend:l:"+str(start+86400000),"allDay:i:1","eventTimezone:s:UTC"])
other="IkinciHesap"
content("insert",base+"/calendars"+sync.replace(account,other),[
    "account_name:s:"+other,"account_type:s:LOCAL","name:s:"+other,"calendar_displayName:s:"+other,
    "visible:i:1","sync_events:i:1","calendar_access_level:i:700","ownerAccount:s:"+other,"calendar_timezone:s:UTC"])
other_row=shell("content","query","--uri",base+"/calendars","--projection","_id","--where","name='"+other+"'")
other_id=re.search(r"_id=(\d+)",other_row).group(1)
content("insert",base+"/events",["calendar_id:i:"+other_id,"title:s:DigerHesapEtkinligi",
    "dtstart:l:"+str(start),"dtend:l:"+str(start+86400000),"allDay:i:1","eventTimezone:s:UTC"])
content("insert",base+"/events",["calendar_id:i:"+cal,"title:s:"+TITLE,
    "dtstart:l:"+str(start),"dtend:l:"+str(start+86400000),"allDay:i:1","eventTimezone:s:UTC"])
shell("pm","grant",APP,"android.permission.READ_CALENDAR")
component=APP+"/tr.olgun.kalangun.Picker"
shell("am","start","-W","-a","android.intent.action.MAIN","-n",component)
def control(label):
    return find(lambda n:n.get("text","").casefold()==label.casefold())
shell("input","keyevent","KEYCODE_BACK")
def header():
    tap(control("Kalan Gün"))
    assert [n.get("text") for n in tree() if n.get("class")=="android.widget.Button"]==["Yeni Sayacı Takvimden Seç","Tüm-Aralık"]
header()
tap(control("Tüm-Aralık"))
find(lambda n:n.get("text")=="Tüm-Aralık")
shell("input","keyevent","KEYCODE_BACK")
header()
tap(control("Yeni Sayacı Takvimden Seç"))
tap(control("Varsayılan takvimi seç"))
tap(control(account))
select_day(DAY)
tap(find(lambda n:"TakvimKontrol" in n.get("text","")))
tap(control("Ekle"))
tap(find(lambda n:n.get("content-desc")=="TakvimKontrol"))
control("Takvimi Düzenle")
shell("input","tap","540","1600")
assert all(n.get("text") not in ("Takvimi Düzenle","Boyutlandır","Sil") for n in tree())
tap(find(lambda n:n.get("content-desc")=="TakvimKontrol"))
tap(control("Takvimi Düzenle"))
find(lambda n:n.get("text")=="30 günlük takvim")
shell("input","keyevent","KEYCODE_BACK")
tap(control("Tüm-Aralık"))
tap(find(lambda n:n.get("resource-id")=="android:id/button1"))
for label,color in [("Arkaplan Rengi","Sarı"),("Çember Rengi","Mor"),("Sayı Rengi","Mavi")]:
    tap(find(lambda n:n.get("text","").startswith(label)))
    tap(control(color))
for _ in range(2):
    tap(control("Ekle"))
tap(find(lambda n:n.get("resource-id")=="android:id/button2"))
raw=shell("cat","/data/data/"+APP+"/shared_prefs/page.xml")
entries=ET.fromstring(raw)
assert not any(n.get("name","").startswith("widget_") for n in entries)
keys=[n.get("name")[5:] for n in entries if n.get("name","").startswith("item_")]
assert len(keys)==2,raw
titles=set()
for key in keys:
    pref=ET.fromstring(shell("cat","/data/data/"+APP+"/shared_prefs/item_"+key+".xml"))
    for prop,value in [("back",0xffffce28),("ring",0xff8946ce),("number",0xff2474da)]:
        assert int(pref.find("int[@name='"+prop+"']").get("value")) & 0xffffffff == value
    titles.add(pref.find("string[@name='title']").text)
    assert pref.find("long[@name='calendar']").get("value")==cal
assert titles=={TITLE,"TakvimKontrol"},titles
print("Verified per-event in-app additions with default calendar and no launcher pins")
tap(find(lambda n:n.get("content-desc")==TITLE))
tap(control("Ana Ekrana Ekle"))
tap(find(lambda n:n.get("package")!=APP and "add" in n.get("text","").lower()))
shell("am","start","-W","-n",component)
if not any(n.get("text")=="Sil" for n in tree()): tap(find(lambda n:n.get("content-desc")==TITLE))
tap(control("Sil"))
tap(find(lambda n:n.get("resource-id")=="android:id/button1"))
tap(find(lambda n:n.get("resource-id")=="android:id/button1"))
raw=shell("cat","/data/data/"+APP+"/shared_prefs/page.xml")
assert "removed_" in raw and "widget_" not in raw,raw
