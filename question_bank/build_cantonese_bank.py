"""Build the independent offline Cantonese learning corpus.

Source lists retain full word meanings, Jyutping and
age-appropriate examples. Never copy whole dictionary entries.
"""
from pathlib import Path
from collections import Counter
import json,re

root=Path(__file__).resolve().parent
sources=[root/"source/cantonese_beginner.psv",
         root/"source/cantonese_expanded.psv",
         root/"source/cantonese_daily.psv"]
out=root/"export/cantonese_beginner.json"
items=[]
for source in sources:
    lines=source.read_text(encoding="utf8").splitlines()
    assert lines.pop(0)=="id|kind|category|hanzi|traditional|jyutping|meaning|emoji|tip"
    for rowno,line in enumerate(lines,2):
        fields=line.split("|")
        if len(fields)!=9: raise ValueError(f"{source.name}:{rowno} has {len(fields)} fields")
        id_,kind,category,hanzi,traditional,jyutping,meaning,emoji,tip=fields
        syllables=jyutping.split()
        assert kind in ("word","phrase"),(source,rowno,kind)
        assert syllables and all(re.fullmatch(r"[a-z]+[1-6]",v) for v in syllables),(source,rowno,jyutping)
        assert re.fullmatch(r"[a-z0-9_]+",id_),(source,rowno,id_)
        if source.name=="cantonese_daily.psv":
            assert len(hanzi)==len(traditional)==len(syllables),(source,rowno,hanzi,traditional,jyutping)
        assert all((hanzi,traditional,meaning,emoji,tip))
        items.append(dict(id=id_,kind=kind,category=category,
                          hanzi=hanzi,traditional=traditional,
                          jyutping=jyutping,meaning=meaning,emoji=emoji,tip=tip))
assert len(items)==306,len(items)
assert len(set(x["id"] for x in items))==len(items)
dupes=Counter((x["hanzi"],x["kind"]) for x in items)
assert all(c==1 for c in dupes.values()),[k for k,v in dupes.items() if v>1]
words=Counter(x["category"] for x in items if x["kind"]=="word")
assert words=={
    "水果乐园":18,"点心茶楼":18,"动物朋友":18,
    "家人称呼":18,"生活小事":18,"身边世界":18,
    "交通出行":12,"校园日常":12,"认识身体":12,
    "运动游戏":12,"岭南文化":12,"温暖的家":12,
    "方向位置":12,"买卖购物":12,"时间日历":12},words
phrases=Counter(x["category"] for x in items if x["kind"]=="phrase")
assert phrases=={
    "日常对话":42,"问路出行":8,"点餐购物":8,"约定时间":8,
    "校园交流":8,"家庭生活":8,"礼貌求助":8},phrases
for category in words:
    pictures={("food_siumai" if x["id"]=="food_siumai" else x["emoji"])
              for x in items if x["kind"]=="word" and x["category"]==category}
    assert len(pictures)>=4,(category,"need four distinct pictures for each listening round")
out.parent.mkdir(parents=True,exist_ok=True)
out.write_text(json.dumps(items,ensure_ascii=False,indent=2)+"\n",encoding="utf8")
print("CANTONESE_ASSETS_OK","words",sum(words.values()),"phrases",sum(phrases.values()),
      "categories",len(words),"output",out)
