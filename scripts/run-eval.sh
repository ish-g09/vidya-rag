#!/usr/bin/env bash
# Runs the 25-question evaluation against a running Vidya server and waits for it to finish.
# Usage: ./scripts/run-eval.sh <label> <model> <VECTOR|BM25|HYBRID>
# Example: ./scripts/run-eval.sh baseline-vector llama3.2:3b VECTOR
set -euo pipefail
LABEL="${1:-run}"
MODEL="${2:-llama3.2:3b}"
MODE="${3:-HYBRID}"
URL="${VIDYA_URL:-http://localhost:8080}"

curl -sf -X POST "$URL/api/eval/run" -H 'Content-Type: application/json' \
  -d "{\"label\":\"$LABEL\",\"model\":\"$MODEL\",\"mode\":\"$MODE\"}" >/dev/null \
  || { echo "Could not start evaluation. Is the server running at $URL and idle?"; exit 1; }

echo "Running '$LABEL' ($MODEL, $MODE)..."
while true; do
  STATUS=$(curl -sf "$URL/api/eval/status")
  if echo "$STATUS" | grep -q '"running":false'; then break; fi
  DONE=$(echo "$STATUS" | sed -E 's/.*"done":([0-9]+).*/\1/')
  printf "\r  %s/25 answered" "$DONE"
  sleep 3
done
echo
if echo "$STATUS" | grep -q '"error":"'; then echo "Failed: $STATUS"; exit 1; fi
echo "Done. Results are in eval-results/ (JSON + CSV) and in the Evaluation tab."
