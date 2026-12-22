"""Run only on the disposable CI emulator; test local application policy."""
import re, subprocess, time, xml.etree.ElementTree as ET
APP="tr.olgun.guvenlierisim"
TARGETS=("com.android.calculator2","com.google.android.calculator","com.android.chrome","com.google.android.calendar","com.android.calendar")
def adb(*args,check=True):
    return subprocess.run(["adb",*args],check=check,text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT).stdout
def shell(*args): return adb("shell",*args)
def dump():
    for _ in range(4):
        shell("uiautomator","dump","/sdcard/window.xml")
        s=shell("cat","/sdcard/window.xml")
        try: return ET.fromstring(s)
        except ET.ParseError: time.sleep(1)
    raise RuntimeError("UI hierarchy unavailable")
def text_node(text):
    for n in dump().iter("node"):
        if n.get("text")==text: return n
    raise RuntimeError("Text not found: "+text)
def tap(n):
    coords=list(map(int,re.findall(r"\d+",n.get("bounds",""))))
    assert len(coords)==4 and coords[2]>coords[0] and coords[3]>coords[1],n.attrib
    shell("input","tap",str((coords[0]+coords[2])//2),str((coords[1]+coords[3])//2)); time.sleep(.5)
def hide_keyboard():
    if "mInputShown=true" in shell("dumpsys","input_method"):
        shell("input","keyevent","4"); time.sleep(.4)
def locate_target():
    for _ in range(12):
        root=dump()
        parent={child:p for p in root.iter() for child in p}
        for node in root.iter("node"):
            pkg=node.get("text")
            if pkg not in TARGETS: continue
            row=parent.get(parent.get(node))
            if row is None: continue
            for sw in row.iter("node"):
                if sw.get("class")=="android.widget.Switch" and sw.get("enabled")=="true":
                    return pkg,sw
        size=shell("wm","size")
        w,h=map(int,re.findall(r"(\d+)x(\d+)",size)[-1])
        shell("input","swipe",str(w//2),str(int(h*.75)),str(w//2),str(int(h*.35)),"350")
        time.sleep(.3)
    raise RuntimeError("No suitable test package visible")
def test():
    for index,value in enumerate(("TestApp42","TestApp42","TestAdmin84","TestAdmin84")):
        fields=[n for n in dump().iter("node") if n.get("class")=="android.widget.EditText"]
        assert len(fields)>=4,"Setup fields not found"
        tap(fields[index]); shell("input","text",value); hide_keyboard()
    tap(text_node("Kurulumu tamamla"))
    time.sleep(1)
    tap(text_node("Kaydettim"))
    time.sleep(.5)
    assert text_node("Paneli Kilitle") is not None
    pkg,sw=locate_target()
    print("Test package:",pkg,flush=True)
    assert sw.get("checked")=="false"
    tap(sw); time.sleep(1)
    package_info=shell("dumpsys","package",pkg)
    assert re.search(r"\bsuspended=true\b",package_info), "Android did not suspend the selected package"
    print("Package suspension confirmed by Android",flush=True)
    _,sw=locate_target()
    assert sw.get("checked")=="true"
    tap(sw); time.sleep(1)
    assert not re.search(r"\bsuspended=true\b",shell("dumpsys","package",pkg)), "Package still suspended"
    print("Package restoration confirmed by Android",flush=True)
    out=adb("uninstall",APP,check=False)
    print("Removal protection result:",out.strip(),flush=True)
    assert "Success" not in out and ("FAILURE" in out.upper() or "Failure" in out), "Management package was unexpectedly removable"
if __name__=="__main__":
    # A separate Python process avoids the emulator action's per-line shell execution.
    result=subprocess.run(["adb","shell","dpm","set-device-owner",APP+"/.ParentAdmin"],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
    print(result.stdout,flush=True)
    owners=shell("dpm","list-owners")
    print(owners,flush=True)
    if result.returncode != 0 or APP not in owners:
        raise RuntimeError("Device Owner enrollment failed; managed policy not verified")
    shell("am","force-stop",APP)
    shell("am","start","-W","-n",APP+"/.MainActivity")
    test()

