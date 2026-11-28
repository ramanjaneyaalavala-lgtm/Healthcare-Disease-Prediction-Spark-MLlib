# Healthcare Disease Prediction Using Apache Spark MLlib

This project trains and compares three Spark MLlib binary classifiers on the original Kaggle Pima Indians Diabetes Dataset. The Scala program reads the untouched CSV into a Spark DataFrame, audits invalid measurements, imputes training medians, assembles and scales features, evaluates all models on a held-out test set, and saves predictions from the best model.

## Dataset

The data is the public [Pima Indians Diabetes Database on Kaggle](https://www.kaggle.com/datasets/mragpavank/diabetes), uploaded by **PAVAN KUMAR D** (`mragpavank`). The underlying Pima dataset originated from the National Institute of Diabetes and Digestive and Kidney Diseases. This Kaggle copy's original `diabetes.csv` has **768 records and 9 columns**: `Pregnancies`, `Glucose`, `BloodPressure`, `SkinThickness`, `Insulin`, `BMI`, `DiabetesPedigreeFunction`, `Age`, and `Outcome`. The first eight are input features; `Outcome` is the binary target (`1` for diabetes, `0` otherwise). The original ZIP and extracted CSV are kept in [`data/original/`](data/original/). See [`data/SOURCE.md`](data/SOURCE.md) for the exact direct download command and SHA-256 checksums.

## Requirements and execution

- Java 11.
- Apache Spark 3.5.7 with Scala 2.12, including `spark-shell`.
- Bash and Python 3 for runtime discovery in the convenience script.

From the `FULL PROJECT` directory, install the official Spark distribution or the matching PyPI package (which includes Spark's Scala shell):

```bash
python3 -m pip install pyspark==3.5.7
./run.sh
```

If Spark is installed separately, set `SPARK_HOME` and run `./run.sh`. The script executes the single `SOURCE CODE.scala` file with `spark-shell` (using a temporary load path because the requested filename contains a space), writes the full console log to `logs/spark_execution.log`, and saves outputs under `results/`. For a conventional sbt project, `build.sbt` provides the matching Spark dependencies and `DiabetesPipeline` is the main class.

## Preprocessing and model design

The CSV is loaded with an explicit nine-column numeric schema and fail-fast parsing. The program checks the expected shape and columns. It audits null/NaN values and invalid measurements. Zero is treated as a missing measurement for `Glucose`, `BloodPressure`, `SkinThickness`, `Insulin`, and `BMI`; negative feature values and nonpositive age are invalid. Valid zero pregnancies are preserved. Only derived DataFrames are changed; the Kaggle CSV remains untouched.

The program splits usable rows into training (80%) and test (20%) subsets with seed `42` **before** fitting preprocessing. Each model has its own Spark `Pipeline` with `Imputer` (median calculated from training rows), `VectorAssembler`, `StandardScaler`, and a classifier. The classifiers are Logistic Regression, Decision Tree, and Random Forest. All three use the same split and feature handling.

The test-set confusion matrix produces accuracy and positive-class precision, recall, and F1. `results/metrics.csv` is the performance comparison table. The highest F1 wins; ties are broken by accuracy and then model name. No metrics are embedded in the code. A run writes the trained Spark `PipelineModel` to `results/best_model/`; the repository includes its archived copy at `results/best_model.zip`.

## Saved evidence and outputs

| Path | Contents |
| --- | --- |
| `data/original/kaggle_mragpavank_diabetes.zip` | Exact ZIP returned by Kaggle |
| `data/original/diabetes.csv` | Original extracted dataset, unchanged |
| `data/SOURCE.md` | Download and verification record |
| `../SOURCE CODE.scala` | Single complete Scala and Spark MLlib source file at repository root |
| `logs/spark_execution.log` | Complete execution log |
| `results/data_quality.csv` | Missing and invalid value audit |
| `results/metrics.csv` | Three-model performance table |
| `results/test_predictions.csv` | Best-model predictions for all held-out rows |
| `results/new_patient_predictions.csv` | Five held-out patient records unseen during training |
| `results/summary.txt` | Counts, method, scores, selected model, and example predictions |
| `results/best_model/` | Fitted Spark pipeline generated when `run.sh` executes |
| `results/best_model.zip` | Archived copy of the saved model for GitHub download |
| `results/INTERPRETATION.md` | Brief interpretation of measured results |
| `screenshots/performance_comparison.png` | Browser screenshot of the actual metrics and quality report |
| `screenshots/new_patient_predictions.png` | Browser screenshot of the actual example predictions |
| `ASSIGNMENT_CHECKLIST.md` | Requirement-by-requirement verification |

The five prediction examples are original Kaggle records from the held-out test split, so they are new to the trained model. They are not fabricated patient data. `probability_of_diabetes` is the model's estimated probability for class 1. This is an educational classifier, not a clinical diagnosis.

The screenshot pages are generated from the CSV and summary files by `render_evidence.py`; `./make_screenshots.sh` captures them with headless Chrome. This makes the visual evidence traceable to the executed outputs.

Run `python3 verify_project.py` to check the downloaded ZIP against the CSV, the original shape and checksum, all reported metrics, the best-model confusion matrix, the held-out examples, the saved model, and screenshot files.

## Interpretation and scalability

The measured comparison and selected model are written by the program to `results/summary.txt`. F1 is the primary selection measure because it combines positive-class precision and recall. The confusion counts in `metrics.csv` make the scores auditable. With 768 rows, test-set scores can vary with the split; the fixed seed makes this run repeatable.

Spark loads the CSV as a distributed DataFrame and executes transformations and aggregations across partitions. Spark MLlib `Pipeline` applies the same preprocessing and model stages during training and prediction. On larger data, Spark can distribute those tasks across worker nodes, while the code and pipeline structure stay the same. This project runs in local mode for reproducibility on one machine; local execution itself does not demonstrate cluster speedup.
