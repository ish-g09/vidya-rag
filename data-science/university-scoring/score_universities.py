#!/usr/bin/env python3
"""
Reproducible scoring model for 25 private/deemed universities in India
as target buyers for Coding Pro's AI-enabled campus & Centre of Excellence.
Reads universities_raw.csv and writes university_scores.csv.
"""
import csv
from pathlib import Path

HERE = Path(__file__).resolve().parent
RAW = HERE / "universities_raw.csv"
OUT = HERE / "university_scores.csv"

WEIGHTS = {
    "nirf": 25.0,
    "naac": 15.0,
    "ai_ds": 15.0,
    "scale": 20.0,
    "placement": 15.0,
    "multi_campus": 10.0,
}

NAAC_MAP = {"A++": 10.0, "A+": 8.5, "A": 7.0, "B++": 5.5, "B+": 4.0, "NA": 5.0}
SCALE_MAP = {"Large": 10.0, "Medium": 7.0, "Small": 4.0, "NA": 5.0}
PLACEMENT_MAP = {"High": 10.0, "Medium": 7.0, "Low": 4.0, "NA": 5.0}


def score_nirf(val: str) -> float:
    val = val.strip()
    if val == "NA" or not val:
        return 4.0  # neutral/conservative score when unranked in NIRF Engg
    rank = int(val)
    # 1..200 mapped smoothly to 10..1
    return round(max(1.0, min(10.0, 10.5 - (rank / 20.0))), 2)


def main() -> None:
    rows = []
    with RAW.open(newline="", encoding="utf-8") as f:
        for r in csv.DictReader(f):
            s_nirf = score_nirf(r["nirf_engg_rank_2024"])
            s_naac = NAAC_MAP.get(r["naac_grade"].strip(), 5.0)
            s_ai = 10.0 if r["has_ai_ds_btech"].strip().lower() == "yes" else 3.0
            s_scale = SCALE_MAP.get(r["scale_tier"].strip(), 5.0)
            s_place = PLACEMENT_MAP.get(r["industry_placement_tier"].strip(), 5.0)
            s_multi = 10.0 if r["multi_campus"].strip().lower() == "yes" else 4.0

            total = (
                s_nirf * WEIGHTS["nirf"]
                + s_naac * WEIGHTS["naac"]
                + s_ai * WEIGHTS["ai_ds"]
                + s_scale * WEIGHTS["scale"]
                + s_place * WEIGHTS["placement"]
                + s_multi * WEIGHTS["multi_campus"]
            ) / 10.0  # weights sum to 100, feature scores are out of 10 -> total out of 100

            rows.append({
                **r,
                "score_nirf": s_nirf,
                "score_naac": s_naac,
                "score_ai_ds": s_ai,
                "score_scale": s_scale,
                "score_placement": s_place,
                "score_multi_campus": s_multi,
                "total_score": round(total, 2),
            })

    rows.sort(key=lambda x: (-x["total_score"], x["name"]))
    for idx, row in enumerate(rows, 1):
        row["rank"] = idx

    fieldnames = ["rank"] + list(rows[0].keys() - {"rank"})
    # Keep deterministic column order
    ordered = [
        "rank", "name", "city", "state", "type",
        "nirf_engg_rank_2024", "naac_grade", "has_ai_ds_btech", "multi_campus",
        "scale_tier", "industry_placement_tier",
        "score_nirf", "score_naac", "score_ai_ds", "score_scale",
        "score_placement", "score_multi_campus", "total_score", "source_url",
    ]
    with OUT.open("w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=ordered)
        w.writeheader()
        w.writerows(rows)

    print(f"Wrote {len(rows)} ranked universities to {OUT.name}. Top 5:")
    for r in rows[:5]:
        print(f"  #{r['rank']} {r['name']} ({r['state']}) -> {r['total_score']}/100")


if __name__ == "__main__":
    main()
