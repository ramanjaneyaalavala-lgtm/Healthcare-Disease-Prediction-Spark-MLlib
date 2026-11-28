#!/usr/bin/env python3
"""Check raw-data integrity and consistency of saved Spark execution results."""

import csv
import hashlib
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parent
assert (ROOT.parent / "DiabetesPipeline.scala").is_file()
RAW = ROOT / "data/original/diabetes.csv"
ARCHIVE = ROOT / "data/original/kaggle_mragpavank_diabetes.zip"
EXPECTED_COLUMNS = [
    "Pregnancies", "Glucose", "BloodPressure", "SkinThickness", "Insulin",
    "BMI", "DiabetesPedigreeFunction", "Age", "Outcome",
]


def csv_rows(path):
    with path.open(newline="", encoding="utf-8") as stream:
        return list(csv.DictReader(stream))


with ZipFile(ARCHIVE) as archive:
    assert archive.namelist() == ["diabetes.csv"]
    assert archive.read("diabetes.csv") == RAW.read_bytes()
assert hashlib.sha256(RAW.read_bytes()).hexdigest() == (
    "698c203a14aa31941d2251175330c9199f3ccdb31597abbba2a3e35416257a72"
)
with RAW.open(newline="", encoding="utf-8") as stream:
    reader = csv.reader(stream)
    assert next(reader) == EXPECTED_COLUMNS
    original = list(reader)
assert len(original) == 768 and all(len(row) == 9 for row in original)

metrics = {row["model"]: row for row in csv_rows(ROOT / "results/metrics.csv")}
assert set(metrics) == {"Logistic Regression", "Decision Tree", "Random Forest"}
test_rows = csv_rows(ROOT / "results/test_predictions.csv")
assert len(test_rows) > 0
for name, row in metrics.items():
    tp, fp, tn, fn = [int(row[key]) for key in ("tp", "fp", "tn", "fn")]
    assert tp + fp + tn + fn == len(test_rows)
    accuracy = (tp + tn) / len(test_rows)
    precision = tp / (tp + fp) if tp + fp else 0.0
    recall = tp / (tp + fn) if tp + fn else 0.0
    f1 = 2 * precision * recall / (precision + recall) if precision + recall else 0.0
    for key, calculated in (
        ("accuracy", accuracy), ("precision", precision), ("recall", recall), ("f1", f1)
    ):
        assert abs(float(row[key]) - calculated) < 0.000001, (name, key)

best_name = sorted(metrics, key=lambda name: (-float(metrics[name]["f1"]),
                                              -float(metrics[name]["accuracy"]), name))[0]
summary = (ROOT / "results/summary.txt").read_text(encoding="utf-8")
assert f"Best model: {best_name}\n" in summary
cm = {
    (actual, predicted): sum(
        int(float(row["Outcome"])) == actual and int(float(row["prediction"])) == predicted
        for row in test_rows
    )
    for actual in (0, 1) for predicted in (0, 1)
}
assert [cm[1, 1], cm[0, 1], cm[0, 0], cm[1, 0]] == [
    int(metrics[best_name][key]) for key in ("tp", "fp", "tn", "fn")
]
examples = csv_rows(ROOT / "results/new_patient_predictions.csv")
assert len(examples) == 5
assert {row["prediction"] for row in examples} == {"0.0", "1.0"}
assert all(row in test_rows for row in examples)
model_dir = ROOT / "results/best_model/metadata"
model_zip = ROOT / "results/best_model.zip"
if model_dir.is_dir():
    assert (model_dir / "part-00000").is_file()
else:
    with ZipFile(model_zip) as archive:
        assert "results/best_model/metadata/part-00000" in archive.namelist()
for image in ("performance_comparison.png", "new_patient_predictions.png"):
    assert (ROOT / "screenshots" / image).stat().st_size > 10000
print("PASS: Kaggle ZIP and CSV integrity, original shape and headers")
print("PASS: three model metrics and saved best-model test predictions")
print("PASS: five unseen example records, saved model, two screenshots")
