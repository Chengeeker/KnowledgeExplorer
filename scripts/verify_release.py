"""Check packaged banks, resources, UI safeguards and CI unit-test reports.

Usage: python scripts/verify_release.py --apk path/to/file.apk
Verifying the signing certificate is a separate step using apksigner.
"""
import argparse
from collections import Counter
import hashlib
import json
from pathlib import Path
import re
from runpy import run_path
import sys
import xml.etree.ElementTree as ET
import zipfile


ROOT = Path(__file__).resolve().parents[1]
BANK = ROOT / "question_bank"
MAIN = ROOT / "app/src/main"
UI = MAIN / "java/com/game/knowledge"
REPORTS = ROOT / "app/build/test-results/testDebugUnitTest"
ORIGINAL_COUNT = 1370
ADDITIONS = 1630


def check_originals(questions):
    # Use the workbook IDs rather than assuming the first two grades have
    # contiguous serial numbers. Revised wording may differ from the original.
    sys.path.insert(0, str(BANK))
    try:
        from convert_bank import read_sheet
        rows = read_sheet(next((BANK / "source").glob("*四选一版.xlsx")))
        next(rows)
        originals = {row["A"].strip() for row in rows if row.get("A", "").strip()}
    finally:
        sys.path.pop(0)
    assert len(originals) == 1200, "Unexpected number of original workbook IDs"
    by_id = {q["id"]: q for q in questions}
    for prefix, counts in (("LGP", {1: 26, 2: 24}), ("PST", {1: 39, 2: 24, 3: 36, 4: 21})):
        ids = {f"{prefix}{grade}-{index:04d}" for grade, size in counts.items()
               for index in range(1, size + 1)}
        originals.update(ids)
        assert ids <= by_id.keys(), f"Missing {prefix} poems: {sorted(ids - by_id.keys())[:5]}"
        poems = [by_id[key] for key in ids]
        assert Counter(q["grade"] for q in poems) == counts
        for q in poems:
            assert q["domain"] == "语文文学" and q["kind"] == "单选题", q["id"]
            if prefix == "LGP":
                assert q["topic"] == ("古诗启蒙" if q["grade"] == 1 else "古诗阅读"), q["id"]
            else:
                assert q["topic"] in ("古诗启蒙", "古诗阅读", "古诗鉴赏"), q["id"]
        if prefix == "PST":
            per_poem = Counter(q["poem"] for q in poems)
            assert len(per_poem) == 40 and set(per_poem.values()) == {3}, "Poster poem coverage"
    assert len(originals) == ORIGINAL_COUNT
    assert originals <= by_id.keys(), f"Missing original IDs: {sorted(originals - by_id.keys())[:5]}"
    assert len(by_id.keys() - originals) == ADDITIONS, "Incomplete additional lessons"
    assert all(by_id[key].get("source_explanation", "").strip() for key in originals), \
        "Missing original source notes"
    conversions = json.loads((BANK / "judgment_conversions.json").read_text("utf8"))
    assert len(conversions) == len({c["id"] for c in conversions}) == 40
    assert all(c["id"] in originals for c in conversions)
    assert {c["answer_only_answer"] for c in conversions} == {"正确", "错误"}
    print("ORIGINAL_IDS_OK", len(originals), "ADDITIONS", ADDITIONS, "JUDGMENTS", len(conversions))


def check_questions(questions):
    assert len(questions) == ORIGINAL_COUNT + ADDITIONS, f"Unexpected question count: {len(questions)}"
    assert len({q["id"] for q in questions}) == len(questions), "Duplicate question IDs"
    assert len({q["question"].strip() for q in questions}) == len(questions), "Repeated prompts"
    assert len({q["explanation"].strip() for q in questions}) == len(questions), "Repeated explanations"
    assert {q["grade"] for q in questions} == set(range(1, 7)), "Expected primary grades 1 through 6"
    core = [q for q in questions if not q.get("extension")]
    assert len(questions) - len(core) <= len(questions) // 50, "More than 2% extension items"
    def scope(q):
        return (q["grade"], q["domain"], q["topic"])
    assert set(map(scope, core)) == set(map(scope, questions)), "Topic has no primary exercises"
    for q in core:
        if q["grade"] <= 2:
            assert "光合作用" not in q["question"] + "".join(q["options"]), q["id"]
    boilerplate = ("对应的正确答案是", "由原判断题转换", "原问题的答案是")
    for q in questions:
        key = q["id"]
        assert all(q[field].strip() for field in ("id", "domain", "topic", "question", "answer")), key
        assert type(q["grade"]) is int and isinstance(q.get("extension", False), bool), key
        assert len(q["options"]) == len({option.strip() for option in q["options"]}) == 4, key
        assert all(option.strip() for option in q["options"]) and q["options"].count(q["answer"]) == 1, key
        note = q["explanation"].strip()
        assert note and note != q["answer"] and not any(text in note for text in boilerplate), key
    check_originals(questions)
    print("QUESTIONS_OK", len(questions), "GRADES", dict(sorted(Counter(q["grade"] for q in questions).items())),
          "EXTENSIONS", sum(q.get("extension", False) for q in questions),
          "ILLUSTRATED", sum(bool(q.get("diagram")) for q in questions))


def check_cantonese(entries):
    assert len({row["id"] for row in entries}) == len(entries), "Duplicate Cantonese IDs"
    assert len({(row["kind"], row["hanzi"]) for row in entries}) == len(entries)
    assert Counter(row["kind"] for row in entries) == {"word": 216, "phrase": 90}
    words = [row for row in entries if row["kind"] == "word"]
    topics = {row["category"] for row in words}
    assert len(topics) == 15 and len({row["category"] for row in entries if row["kind"] == "phrase"}) == 7
    for topic in topics:
        pictures = {row["id"] if row["id"] == "food_siumai" else row["emoji"]
                    for row in words if row["category"] == topic}
        assert len(pictures) >= 4, f"Not enough different picture choices in {topic}"
    for row in entries:
        assert re.fullmatch(r"[a-z0-9_]+", row["id"]), row["id"]
        assert re.fullmatch(r"[a-z]+[1-6]( [a-z]+[1-6])*", row["jyutping"]), row["id"]
        assert all(row[k].strip() for k in ("hanzi", "traditional", "meaning", "emoji", "tip")), row["id"]
    print("CANTONESE_OK", len(words), "WORDS", len(entries)-len(words), "PHRASES", len(topics), "WORD_TOPICS")


def packaged_json(bundle, file):
    name = "assets/" + file.name
    assert bundle.namelist().count(name) == 1, f"Expected exactly one {name}"
    actual = json.loads(bundle.read(name))
    assert actual == json.loads(file.read_text("utf8")), f"{name} differs from {file}"
    return actual


def check_apk(apk):
    assert apk.is_file(), f"APK missing: {apk}"
    with zipfile.ZipFile(apk) as bundle:
        check_questions(packaged_json(bundle, BANK / "export/questions.json"))
        check_cantonese(packaged_json(bundle, BANK / "export/cantonese_beginner.json"))
        voices = packaged_json(bundle, MAIN / "assets/cantonese_tts_catalog.json")
        assert [rule["name"] for rule in voices] == ["G 讯飞小美（粤语）"], "Unexpected online speech preset"
        names = bundle.namelist()
        assert not any(n.startswith("assets/cantonese_audio/") for n in names), "Obsolete audio assets"
        assert not any("cosyvoice" in n.lower() or "mnn" in n.lower() for n in names), "Bundled model"
        assert apk.stat().st_size < 35_000_000, "Unexpected APK size; check for large models"
        sound_files = [MAIN / f"res/raw/{name}.wav" for name in (
            "adventure_loop", "tap", "retry", "success",
            "cue_reveal", "cue_badge", "cue_step", "cue_coin", "cue_victory", "cue_bookmark"
        )]
        expected = Counter(hashlib.sha256(path.read_bytes()).digest() for path in sound_files)
        actual = Counter(hashlib.sha256(bundle.read(n)).digest() for n in names
                         if n.startswith("res/") and n.endswith(".wav"))
        assert actual == expected, "Background music or sound effects differ from source"
    print("AUDIO_RESOURCES_OK", len(sound_files))
    print("APK_SIZE", apk.stat().st_size)
    print("APK_SHA256", hashlib.sha256(apk.read_bytes()).hexdigest())


def check_reports():
    suites = {}
    for file in sorted(REPORTS.glob("TEST-*.xml")):
        report = ET.parse(file).getroot()
        assert report.tag == "testsuite", file
        assert not any(int(report.get(k, "0")) for k in ("errors", "failures", "skipped")), file
        assert not any(report.find(".//"+tag) is not None
                       for tag in ("error", "failure", "skipped")), file
        count = int(report.attrib["tests"])
        assert count == len(report.findall("testcase")) > 0, file
        suites[report.attrib["name"].split(".")[-1]] = count
    assert suites, f"No Gradle test reports in {REPORTS}"
    for test in (ROOT / "app/src/test/java/com/game/knowledge").glob("*Test.kt"):
        required = len(re.findall(r"(?m)^\s*@Test\b", test.read_text("utf8")))
        assert suites.get(test.stem, 0) >= required, f"Incomplete test suite: {test.stem}"
    print("UNIT_TESTS_OK", sum(suites.values()), suites)


def check_ui_routes():
    for check in ("check_interaction_routes.py", "check_tablet_pcm.py", "check_tablet_next_button.py"):
        run_path(str(ROOT / "scripts" / check))
    # These source checks cover wiring, not runtime audio quality or device acceptance.
    code = {f.stem: f.read_text("utf8") for f in UI.glob("*.kt")}

    def expect(file, *terms):
        compact = re.sub(r"\s+", "", code[file])
        for term in terms:
            assert re.sub(r"\s+", "", term) in compact, f"{file}: missing {term}"

    expect("Duel", "DuelRaceNotice.forSide(speed,raceWinner,0)", "DuelRaceNotice.forSide(speed,raceWinner,1)",
           "if(status.isNotBlank())", "对方已抢答成功", "你抢答成功")
    expect("MainActivity", "LocalShowPinyin provides vm.showPinyin",
           "CANTONESE -> CantonesePlayground", "JOURNAL -> JournalScreen", "BOARD -> ExplorerBoardScreen",
           "PrivacyNotice", "enableEdgeToEdge", "MusicContinuityPolicy.shouldPauseForLifecycle",
           "SoundEffectOnInteraction")
    expect("KnowledgeViewModel", "QuestionFilterChoices.restore(", "SessionCheckpointStore",
           "ExplorerBoardStore", "LearningStatsStore", "DailyGoalTracker",
           "fun openSettings()", 'putBoolean("showPinyin", showPinyin)')
    expect("Visuals", "fun KnowledgeDialog(")
    expect("ExplorerBoardEngine", "enum class BoardDecisionKind", "fun routeQuestionPool(")
    expect("BufferedSpeechPlayer", "prefillStaticPcm(")
    expect("KnowledgeSettings", 'SettingToggle("显示拼音"', 'SettingToggle("加入拓展题"')
    expect("PinyinText", 'Transliterator.getInstance("Han-Latin")', "PinyinSpan",
           "PinyinLineHeightSpan", "PinyinGlyphLayout.scaleFor")
    expect("TapGuard", "fun block(", "tapGuardBoundary")
    for name, text in code.items():
        if name != "PinyinText" and not name.startswith("Cantonese"):
            assert not re.search(r"(?<!\w)Text\s*\(", text), f"Bypassed shared pinyin text in {name}"
    expect("Screens", "onCantonese:()->Unit", "LessonExplanation(q)", "LocalJournal.current")
    expect("TabletLayouts", "LessonExplanation(q)")
    expect("CantonesePlayground", "LocalShowPinyin provides false", "CantoneseSystemTtsPanel(voice)",
           "CantoneseHttpTtsPanel(voice)", "voice::updateVolumePercent", "phrase_hello", "CantoQuiz(",
           "BRIDGE -> CantoneseChallengeScreen(", "TREASURE -> CantoneseChallengeScreen(",
           "DIALOGUE -> CantoneseWebsiteChoiceGameScreen(", "CantoneseWebsiteGame.REPLY",
           "STORIES -> CantoneseStoryHouse(", "feedback?.success()", "feedback?.error()", "voice.stop()")
    expect("CantoneseAudio", "system.ready || http.available", "http.generate(", "system.speak(",
           "fun hasAudio(word:CantoneseWord)", 'app.filesDir,"cantonese_samples"',
           "LoudnessEnhancer(active.audioSessionId)", "cantoneseVoiceVolume",
           "CantoneseVolumePolicy.playerGain(volumePercent)")
    assert "CantoneseOnlineSite" not in code["CantonesePlayground"]
    assert "bundledFile(" not in code["CantoneseAudio"]
    expect("CantoneseVolumePolicy", "DEFAULT_PERCENT=150", "MAX_PERCENT=200", "MIN_PERCENT=0")
    expect("KidFeedback", "fun tap() {pulse(14);audio.tap()}", "fun success() {pulse(35);audio.success()}",
           "fun error() {pulse(38,double=true);audio.retry()}")
    manifest = ET.parse(MAIN / "AndroidManifest.xml")
    android = "{http://schemas.android.com/apk/res/android}"
    assert any(node.get(android + "name") == "android.permission.RECORD_AUDIO"
               for node in manifest.findall("uses-permission"))
    assert any(node.get(android + "name") == "android.hardware.microphone" and
               node.get(android + "required") == "false" for node in manifest.findall("uses-feature"))
    print("UI_WIRING_OK", "duel", "pinyin", "learning journal", "Cantonese", "feedback")


def main():
    if not __debug__:
        raise RuntimeError("Run verification without Python -O so regression assertions are enabled")
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path, help="APK to check, defaults to the current version's signed APK")
    apk = parser.parse_args().apk
    if apk is None:
        gradle = (ROOT / "app/build.gradle.kts").read_text("utf8")
        version = re.search(r'\bversionName\s*=\s*"([^"]+)"', gradle).group(1)
        apk = ROOT / f"KnowledgeExplorer-v{version}-signed.apk"
    check_apk(apk)
    check_reports()
    check_ui_routes()
    print("ALL_CHECKS_PASSED")


if __name__ == "__main__":
    main()
