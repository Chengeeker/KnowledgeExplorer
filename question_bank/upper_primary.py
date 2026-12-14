"""Grade 3–6 notes and replacement questions. Match stable IDs, not row order."""
from pathlib import Path
import re

if __package__:
    from .specific_notes import CITY_FEATURES, COUNTRY_LOCATION, POEM_NOTES
else:
    from specific_notes import CITY_FEATURES, COUNTRY_LOCATION, POEM_NOTES

# Keep less familiar place names and specialist terminology out of ordinary rounds.
EXTENSIONS = {
    600,
    605, 606, 607, 608, 610, 613, 614, 615, 616, 617, 623, 624, 625, 626, 628,
    632, 633, 635, 637, 638, 639, 641, 645, 650, 664, 686, 687, 782,
    853, 863, 866, 886, 908, 931, 946, 956, 966, 968, 978, 986,
    1040, 1076, 1082, 1103, 1124, 1126, 1128, 1136, 1141, 1143, 1149, 1170,
}


def _records(filename):
    seen = set()
    for line in Path(__file__).with_name(filename).read_text(encoding="utf8").splitlines():
        if not line or line.startswith("#"):
            continue
        key, *cells = line.split("|")
        if key in seen or not all(cells):
            raise ValueError(f"{filename}: check {key}")
        seen.add(key)
        yield key, cells


def _revise_poem(row, notes, number):
    title = re.search("《(.+?)》", row["question"])[1]
    author_note, couplet_note, word_note = notes[title]
    if number % 3 == 1:
        row["question"] = f"《{title}》的作者是谁？"
        if title == "凉州词":
            row["question"] = "以“葡萄美酒夜光杯”开头的《凉州词》是谁写的？"
        return f"《{title}》的作者是{row['answer']}。这首诗{author_note}"
    if number % 3 == 2:
        first = re.search("“(.+?)”", row["question"])[1]
        return f"“{first}，{row['answer']}。”{couplet_note}"
    if title == "凉州词":
        row.update(question="《凉州词》里“欲饮琵琶马上催”，诗中写到了哪种乐器？",
                   answer="琵琶", options=["二胡", "琵琶", "古筝", "竹笛"])
    return word_note


def revise_upper(rows):
    """Apply original notes, wording fixes and same-topic substitutions in place."""
    records = {int(key): cells for key, cells in _records("upper_primary.psv")}
    poems = dict(_records("upper_poems.psv"))
    for row in rows:
        if row["grade"] not in range(3, 7):
            continue
        prefix, _, num = row["id"].partition("-")
        if not num.isdecimal():
            continue
        n = int(num)
        if prefix in {"PST3", "PST4"}:
            row["explanation"] = _revise_poem(row, poems, n)
            continue
        if prefix != f"GK{row['grade']}" or not 401 <= n <= 1200:
            continue
        question, answer = row["question"], row["answer"]
        if 428 <= n <= 454:
            city = question.removeprefix("下列城市").split("位于")[0]
            row["question"] = f"{city}位于哪个省级行政区？"
            fact = CITY_FEATURES[city]
            if answer.removesuffix("省").split("壮族")[0] in fact:
                note = fact
            else:
                note = f"{city}在{answer}。" + fact
        elif 491 <= n <= 519:
            title = re.search("《(.+?)》", question)[1]
            note = f"《{title}》是{answer}的作品。" + POEM_NOTES[title]
            row["question"] = question.replace("古诗", "古诗词")
            if n == 492:
                row["question"] = "谁在《望庐山瀑布》里写出了“疑是银河落九天”的想象？"
            if n == 497:
                row["question"] = "《登鹳雀楼》中劝人“更上一层楼”的诗人是谁？"
            if n == 510:
                row["question"] = "哪位诗人在《元日》里写到“总把新桃换旧符”？"
            if n == 516:
                row["question"] = "谁在重阳节写下了“遥知兄弟登高处，遍插茱萸少一人”？"
        elif 801 <= n <= 830:
            country = re.split("主要位于|位于|的本土", question, 1)[0]
            if n in {817, 821, 822}:
                row["question"] = f"{country}的本土位于哪个大洲？"
            note = f"在{answer}的地图上找{country}。" + COUNTRY_LOCATION[country]
        else:
            note, *edits = records[n]
            if 401 <= n <= 427:
                area = question.removeprefix("我国").split("的")[0]
                label = "省会" if area.endswith("省") else "首府"
                row["question"] = f"{area}的{label}是哪里？"
                note = f"{area}的{label}是{answer}。{note}"
            if len(edits) == 1:
                row["question"] = edits[0]
            elif len(edits) == 5:
                question, *choices = edits
                row.update(question=question, options=choices, answer=choices[0],
                           source="万象探险家·小学情境题", source_explanation=note, kind="单选题")
            elif edits:
                raise ValueError(f"Check edits for {row['id']}")
        row["explanation"] = note
        row["explanation_method"] = "reviewed_upper"
        if n in EXTENSIONS:
            row["extension"] = True
