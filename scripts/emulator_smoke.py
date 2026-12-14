"""Smoke test on a disposable GitHub Actions emulator. Never target a personal device."""
import os
from pathlib import Path
import re
import subprocess
import time
from xml.etree import ElementTree as ET

if os.getenv("GITHUB_ACTIONS") != "true":
    raise SystemExit("This smoke test is only for ephemeral CI emulators.")
out = Path("smoke")
out.mkdir(exist_ok=True)


def adb(*args):
    return subprocess.check_output(["adb", *map(str,args)], timeout=45)


def shell(*args):
    return adb("shell", *args).decode().strip()


if shell("getprop","ro.kernel.qemu") != "1":
    raise SystemExit("Expected a disposable emulator")


def snapshot(name):
    (out / (name+".png")).write_bytes(adb("exec-out","screencap","-p"))


def locate(label, exact=False):
    nodes=ET.Element("hierarchy")
    for _ in range(6):
        time.sleep(.6)
        # Android may still be attaching the accessibility root on cold start.
        # Never reuse a previous screen's XML after a failed dump.
        path="/sdcard/knowledge.xml"
        try:
            if path not in shell("uiautomator","dump",path):
                continue
            nodes=ET.fromstring(adb("exec-out","cat",path))
        except (ET.ParseError, subprocess.CalledProcessError):
            continue
        for node in nodes.iter("node"):
            text=node.get("text","")
            if (text==label if exact else label in text):
                print("Found",label,node.get("bounds"))
                return list(map(int,re.findall(r"-?\d+",node.get("bounds"))))
    print([el.get("text") for el in nodes.iter("node") if el.get("text")])
    raise AssertionError("Missing control: "+label)


def tap(label,exact=False):
    left,top,right,bottom=locate(label,exact)
    shell("input","tap",(left+right)//2,(top+bottom)//2)


try:
    print(adb("install","-r","app/build/outputs/apk/debug/app-debug.apk"))
    shell("wm","size","1080x2160")
    shell("wm","density","420")
    shell("am","start","-W","-n","com.game.knowledge/.MainActivity")
    locate("科普小课堂")
    tap("修改")
    locate("学习年级")
    tap("3年级", True)
    locate("加入拓展题")
    snapshot("phone-grade")
    locate("全部（543）")
    tap("加入拓展题")
    locate("全部（544）")
    tap("加入拓展题")
    locate("全部（543）")
    tap("传统文化")
    locate("四大发明")
    tap("四大发明")
    locate("✓ 四大发明")
    snapshot("phone-scope")
    tap("完成 ·")
    locate("3年级 · 传统文化 · 四大发明")
    shell("wm","density","240")
    shell("wm","size","1920x1200")
    time.sleep(2)
    tap("修改")
    try:
        locate("✓ 四大发明")
    except AssertionError:
        shell("input","swipe",360,960,360,550,400)
        locate("✓ 四大发明")
    snapshot("tablet-scope")
    tap("完成 ·")
    tap("科普小课堂")
    locate("四大发明")
    locate("A　")
    locate("D　")
    snapshot("tablet-clues")
    tap("✨ 揭晓答案", True)
    locate("☆ 收藏这张知识卡", True)
    snapshot("tablet-lesson")
    tap("☆ 收藏这张知识卡", True)
    locate("已收藏")
    tap("继续探索")
    locate("2/10")
    print("SCOPE_AND_LESSON_SMOKE_OK")
finally:
    snapshot("last")
    print(shell("logcat","-d","-b","crash")[-1400:])
