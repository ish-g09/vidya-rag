#!/usr/bin/env bash
set -euo pipefail

echo "1. Checking Ollama..."
command -v ollama >/dev/null || { echo "Install Ollama from https://ollama.com/download"; exit 1; }
ollama list >/dev/null 2>&1 || (ollama serve >/tmp/ollama.log 2>&1 & sleep 3)

echo "2. Pulling local models (<4B params)..."
ollama pull llama3.2:3b
ollama pull qwen2.5:1.5b
ollama pull nomic-embed-text

echo "3. Downloading offline Vosk speech model (if missing)..."
mkdir -p models
if [ ! -d "models/vosk-model-small-en-in-0.4" ]; then
  curl -sL -o /tmp/vosk.zip https://alphacephei.com/vosk/models/vosk-model-small-en-in-0.4.zip
  unzip -q /tmp/vosk.zip -d models && rm /tmp/vosk.zip
fi

echo "4. Building & starting Vidya on http://localhost:8080 ..."
./mvnw -q spring-boot:run
