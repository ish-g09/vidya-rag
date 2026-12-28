# One-Page Note: Tools Used, Time Spent & Week-One Plan

## 1. Tools Used & Where
- **Java 21 + Spring Boot 3.5 + Spring AI (Ollama starter)**: Core REST API, static web UI, and local LLM/embedding orchestration (`AnswerService`, `IndexService`).
- **Ollama (`llama3.2:3b`, `qwen2.5:1.5b`, `nomic-embed-text`)**: 100% local inference and embeddings with zero cloud calls.
- **Apache PDFBox 3.0.8**: Page-by-page text extraction so every chunk preserves its exact 1-based PDF page number.
- **Vosk (`0.3.38` + `vosk-model-small-en-in-0.4`)**: Offline Indian-English speech-to-text for voice questions.
- **Python 3 (stdlib)**: Reproducible university scoring pipeline (`score_universities.py`) and eval log inspection.
- **AI Coding Assistant (Antigravity)**: Used to scaffold Spring Boot boilerplate, frontend CSS/JS, and draft unit tests; all architecture choices, evaluation questions, and failure analyses were reviewed and verified locally.

## 2. Time Spent
- **~10 hours total**:
  - ~3.5 hrs: PDF ingestion, chunking, hybrid BM25 + vector retriever, and citation UI.
  - ~1.5 hrs: Offline Vosk voice integration and debugging native library compatibility.
  - ~2.5 hrs: Writing the 25 grounded eval questions, running 3 full benchmarks, and analyzing failures.
  - ~1.5 hrs: Researching public NIRF 2024 / NAAC data for 25 private universities and writing the scoring model.
  - ~1.0 hr: `setup.sh`, `README.md`, tests, and pitch preparation.

## 3. What I Would Build in Week One at Reducate.ai / Planto.ai
1. **Table-Aware PDF Chunking**: Fix the top failure mode (`H07`, `E06`) by extracting syllabus credit tables as structured Markdown/JSON rows before embedding.
2. **Evaluation Harness for Vani / Coding Pro**: Extend Vidya's automated 25-question evaluator into a CI regression suite for Planto OS / Coding Pro copilots (tracking latency, p95, RAM, and hallucination rate per prompt/model change).
3. **University Lead Enrichment Pipeline**: Automate public NIRF/NAAC/AICTE scraping to keep the Coding Pro target-university scoring sheet updated quarterly.
