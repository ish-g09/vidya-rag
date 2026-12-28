# Vidya: On-Device Curriculum Assistant

Vidya is a local question-answering assistant and evaluation tool built with **Java 21, Spring Boot 3.5, Spring AI, and Ollama**. It runs over the **157-page AICTE Model Curriculum for B.Tech CSE (AI and Data Science)**.

Everything runs on your laptop with no cloud calls and no paid APIs. Every answer points back to the exact PDF page it came from (`/document.pdf#page=N`), and if the answer is not in the PDF, Vidya says so instead of guessing. It also includes offline voice input using Vosk (`vosk-model-small-en-in-0.4`), inspired by Planto.ai's on-device Vani voice agent.

---

## Run it in under 10 minutes

**What you need:** Java 21+, [Ollama](https://ollama.com/download), `curl`, and `unzip`.

```bash
git clone <your-repo-url> && cd vidya-rag
./setup.sh
```

`setup.sh` starts Ollama if it is not already running, pulls `llama3.2:3b` (3B), `qwen2.5:1.5b` (1.5B), and `nomic-embed-text`, downloads the 54 MB offline Vosk speech model, and starts the app at **http://localhost:8080**.
*(On the first run, it embeds all 273 chunks once and caches them under `data/index/` so future startups take a couple of seconds.)*

To run the unit tests:
```bash
./mvnw test
```

---

## Part B: Evaluation Results (25 Questions)

I wrote 25 test questions in [`eval/questions.json`](eval/questions.json): **10 easy**, **10 hard**, and **5 whose answer is not in the document**.
You can re-run any configuration from the **Evaluation** tab in the UI or from the terminal with `./scripts/run-eval.sh <label> <model> <VECTOR|BM25|HYBRID>`.

| Run | Model (<4B) | Retrieval | Accuracy | Easy | Hard | Not in doc | Hallucination rate | Retrieval hit | Avg time | Peak RAM (Model + App) |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| `baseline-vector` | `llama3.2:3b` | `VECTOR` | **78%** | 70% | 75% | **100%** | 16% | 95% | 4.5 s | 2,738 + 69 MB |
| `hybrid-retrieval` | `llama3.2:3b` | `HYBRID` | **76%** | 80% | 60% | **100%** | 16% | 95% | 4.4 s | 2,738 + 66 MB |
| `small-model-qwen1.5b` | `qwen2.5:1.5b` | `HYBRID` | **68%** | 60% | 60% | **100%** | 20% | 95% | **2.0 s** | **1,417 + 89 MB** |

*(Full JSON and CSV logs for every question are in `eval-results/`.)*

### Three Worst Failures and What I Would Fix Next
1. **`E06` ("What is the course code of Applied AI?")** -> Expected `PC305`, got `XXNNN`:
   - *Why it happened:* Page 106 mentions `Course Title: Applied AI` next to the generic elective placeholder `XXNNN`, which ranked higher than the Semester V summary table on page 26 (`PC305`).
   - *Next fix:* Parse the semester summary tables (pages 16 to 27) into structured rows or down-rank `XXNNN` placeholder text when a `PC` code exists.
2. **`H07` ("What is the total number of credits in Semester III?")** -> Expected `27.5`, got `3`:
   - *Why it happened:* Retrieval picked up individual syllabus pages (page 81) instead of the Semester III credit summary table on page 25 (`TOTAL 31 23 1 7 27.5`).
   - *Next fix:* Use table-aware chunking so the `SEMESTER III` header and its `TOTAL` row always stay in the same chunk.
3. **`H01` ("Theory courses: internal vs end-semester weightage?")** -> Expected `40% / 60%`, got `10 marks...` in `HYBRID`:
   - *Why it happened:* The heading `F. Evaluation Scheme` sits at the bottom of page 20, while the `40% / 60%` rule is at the top of page 21.
   - *Next fix:* Carry section subheadings like `F. Evaluation Scheme` across page boundaries the same way `PdfChunker` already carries `Course Title`.

---

## Part C: 25 Private Universities Scored for Coding Pro

All files are in [`data-science/university-scoring/`](data-science/university-scoring/):
- [`universities_raw.csv`](data-science/university-scoring/universities_raw.csv): public NIRF 2024 and NAAC data
- [`score_universities.py`](data-science/university-scoring/score_universities.py): Python script that computes the normalised scores and ranks
- [`university_scores.csv`](data-science/university-scoring/university_scores.csv): final scored list
- [`METHODOLOGY.md`](data-science/university-scoring/METHODOLOGY.md): feature weights, why the top 5 are at the top, and data caveats
