# One-Page Note: Tools Used, Time Spent, and Week-One Plan

## 1. Tools Used and Where
- **Java 21, Spring Boot 3.5, and Spring AI (Ollama starter):** Built the REST API, static web UI, and local model/embedding calls (`AnswerService`, `IndexService`).
- **Ollama (`llama3.2:3b`, `qwen2.5:1.5b`, `nomic-embed-text`):** Ran all LLM inference and embeddings locally on my laptop.
- **Apache PDFBox 3.0.8:** Extracted text page by page so every chunk keeps its exact 1-based PDF page number.
- **Vosk (`0.3.38` with `vosk-model-small-en-in-0.4`):** Added offline Indian-English speech-to-text so voice queries stay on-device too.
- **Python 3 (standard library):** Wrote the university scoring script (`score_universities.py`) and checked evaluation logs.
- **Antigravity (AI coding assistant):** Helped scaffold the Spring Boot boilerplate, frontend CSS/JS, and initial test cases. I designed the retrieval/eval pipeline, wrote the 25 test questions, debugged the Vosk native library issue, and verified every result locally.

## 2. Time Spent (~10 hours total)
- **3.5 hours:** PDF chunking, hybrid BM25 + vector search, citation UI, and PDF page viewer.
- **1.5 hours:** Offline Vosk voice input and fixing the native dylib symbol mismatch on macOS.
- **2.5 hours:** Writing the 25 grounded questions, running all 3 benchmarks, and analysing the worst failures.
- **1.5 hours:** Collecting public NIRF 2024 / NAAC data for 25 private universities and writing the scoring script.
- **1.0 hour:** Writing `setup.sh`, `README.md`, unit tests, and the demo pitch notes.

## 3. What I Would Build in Week One With You
1. **Table-aware PDF parsing:** Fix the main failure mode I saw (`H07`, `E06`) by extracting curriculum credit tables as clean structured rows before embedding.
2. **Automated eval regression checks:** Turn Vidya's 25-question evaluator into a repeatable test suite for Vani and Coding Pro copilots so every prompt or model change reports accuracy, p95 latency, RAM, and hallucination rate before shipping.
3. **Live university lead scoring:** Automate quarterly updates of NIRF, NAAC, and AICTE public disclosures into the Coding Pro university scoring sheet.
