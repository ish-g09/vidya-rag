# Vidya — On-Device Curriculum AI Assistant

Fully offline RAG assistant + evaluation workbench built in **Java 21 + Spring Boot 3.5 + Spring AI + Ollama** over the **157-page AICTE Model Curriculum for B.Tech CSE (AI & Data Science)**.

Zero cloud calls. Zero paid APIs. Every answer cites the exact PDF page (`[P1]` -> `/document.pdf#page=N`) and refuses when the answer is not in the document. Includes **offline voice input** via Vosk (`vosk-model-small-en-in-0.4`), inspired by Planto.ai's on-device Vani voice agent.

---

## Run in under 10 minutes

**Prerequisites:** Java 21+, [Ollama](https://ollama.com/download), `curl`, `unzip`.

```bash
git clone <your-repo-url> && cd vidya-rag
./setup.sh
```

`setup.sh` starts Ollama (if needed), pulls `llama3.2:3b` (3B), `qwen2.5:1.5b` (1.5B), and `nomic-embed-text`, downloads the 54 MB offline Vosk speech model, and launches the app on **http://localhost:8080**.
*(First startup embeds 273 chunks once and caches them under `data/index/`.)*

Run unit tests:
```bash
./mvnw test
```

---

## Part B: Evaluation Results (25 Questions)

Test set in [`eval/questions.json`](eval/questions.json): **10 easy**, **10 hard**, **5 unanswerable**.
Reproduce any run via the **Evaluation** tab in the UI or `./scripts/run-eval.sh <label> <model> <VECTOR|BM25|HYBRID>`.

| Run | Model (<4B) | Retrieval | Accuracy | Easy | Hard | Not-in-Doc | Hallucination Rate | Retrieval Hit | Avg Latency | Peak RAM (Model + App) |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| `baseline-vector` | `llama3.2:3b` | `VECTOR` | **78%** | 70% | 75% | **100%** | 16% | 95% | 4.5 s | 2,738 + 69 MB |
| `hybrid-retrieval` | `llama3.2:3b` | `HYBRID` | **76%** | 80% | 60% | **100%** | 16% | 95% | 4.4 s | 2,738 + 66 MB |
| `small-model-qwen1.5b` | `qwen2.5:1.5b` | `HYBRID` | **68%** | 60% | 60% | **100%** | 20% | 95% | **2.0 s** | **1,417 + 89 MB** |

*(Raw JSON & CSV logs for every question are committed in `eval-results/`.)*

### Three Worst Failures & Next Fixes
1. **`E06` — "What is the course code of Applied AI?"** (`Expected: PC305`, `Got: XXNNN`):
   - *Why:* Page 106 contains `Course Title: Applied AI` in the *Elective* context/table header `XXNNN`, which outranked the Semester V summary table on page 26 (`PC305`).
   - *Fix:* Parse curriculum summary tables (pages 16–27) into structured rows or boost exact `PC\d{3}` code matches over `XXNNN` placeholders.
2. **`H07` — "What is the total number of credits in Semester III?"** (`Expected: 27.5`, `Got: 3`):
   - *Why:* Retrieved syllabus pages (p.81) instead of the Semester III credit summary table on p.25 (`TOTAL 31 23 1 7 27.5`).
   - *Fix:* Add table-aware chunking so `SEMESTER III` + `TOTAL` rows stay together in one chunk.
3. **`H01` — "Theory courses: internal vs end-semester weightage?"** (`Expected: 40% / 60%`, `Got: 10 marks...` under `HYBRID`):
   - *Why:* Page 21 splits the heading `F. Evaluation Scheme` (on p.20) from the `40% / 60%` text (top of p.21).
   - *Fix:* Carry forward section subheadings (`F. Evaluation Scheme`) across page boundaries just like `Course Title`.

---

## Part C: 25 Private Universities Scored for Coding Pro

Located in [`data-science/university-scoring/`](data-science/university-scoring/):
- [`universities_raw.csv`](data-science/university-scoring/universities_raw.csv) — public NIRF 2024 & NAAC inputs
- [`score_universities.py`](data-science/university-scoring/score_universities.py) — reproducible Python scoring script
- [`university_scores.csv`](data-science/university-scoring/university_scores.csv) — full ranked output
- [`METHODOLOGY.md`](data-science/university-scoring/METHODOLOGY.md) — feature weights, Top-5 rationale, and honest caveats
