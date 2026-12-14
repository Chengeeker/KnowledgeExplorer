"""Child-facing edits over the imported workbooks and poster poems.

Rows use stable question IDs, never workbook line numbers. Unchanged fields
and the original source metadata survive a rebuild.
"""
from pathlib import Path


def revise_lower(rows):
    by_id = {q["id"]: q for q in rows if q["grade"] in (1, 2)}
    path = Path(__file__).with_name("source") / "lower_primary.psv"
    seen = set()
    for line in path.read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        qid, note, *edits = line.split("|")
        if qid in seen or qid not in by_id or not note.strip() or len(edits) > 2:
            raise ValueError(f"Invalid lower-primary edit for {qid}")
        seen.add(qid)
        q = by_id[qid]
        q.update(explanation=note, explanation_method="manual_lower_primary")
        if edits and edits[0]:
            q["question"] = edits[0]
        if len(edits) == 2:
            choices = edits[1].split(",")
            if len(choices) != 4 or len(set(choices)) != 4 or not all(choices):
                raise ValueError(f"Invalid revised choices for {qid}")
            q.update(answer=choices[0], options=choices)
