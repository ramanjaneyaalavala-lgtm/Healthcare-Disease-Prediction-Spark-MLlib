#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SPARK_HOME="${SPARK_HOME:-$(python3 -c 'import os, pyspark; print(os.path.dirname(pyspark.__file__))' 2>/dev/null || true)}"
if [[ -z "$SPARK_HOME" || ! -x "$SPARK_HOME/bin/spark-shell" ]]; then
  echo "Spark not found. Install pyspark==3.5.7 or set SPARK_HOME to an Apache Spark 3.5.7 installation." >&2
  exit 1
fi

export SPARK_HOME
export SPARK_LOCAL_IP=127.0.0.1
export DIABETES_CSV="$PROJECT_DIR/data/original/diabetes.csv"
export DIABETES_RESULTS="$PROJECT_DIR/results"
mkdir -p "$PROJECT_DIR/logs" "$DIABETES_RESULTS"
rm -f "$DIABETES_RESULTS/metrics.csv" "$DIABETES_RESULTS/new_patient_predictions.csv" \
  "$DIABETES_RESULTS/summary.txt"
SOURCE_LOAD_DIR="$(mktemp -d)"
trap 'rm -rf "$SOURCE_LOAD_DIR"' EXIT
cp "$PROJECT_DIR/../SOURCE CODE.scala" "$SOURCE_LOAD_DIR/source.scala"
cd "$PROJECT_DIR"

printf ':load %s/source.scala\nDiabetesPipeline.main(Array(sys.env("DIABETES_CSV"), sys.env("DIABETES_RESULTS")))\n:quit\n' "$SOURCE_LOAD_DIR" |
  "$SPARK_HOME/bin/spark-shell" \
    --master 'local[2]' \
    --driver-memory 2g \
    2>&1 | tee "$PROJECT_DIR/logs/spark_execution.log"

test -s "$DIABETES_RESULTS/metrics.csv"
test -s "$DIABETES_RESULTS/new_patient_predictions.csv"
test -s "$DIABETES_RESULTS/summary.txt"
test -d "$DIABETES_RESULTS/best_model"
echo "Completed. Results: $DIABETES_RESULTS"
