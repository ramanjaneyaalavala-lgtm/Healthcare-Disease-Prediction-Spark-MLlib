# Assignment requirement verification

| Requirement | Evidence |
| --- | --- |
| Public original Kaggle dataset, source, owner, file, shape, columns, preserved copy | `data/SOURCE.md`, `data/original/kaggle_mragpavank_diabetes.zip`, `data/original/diabetes.csv` |
| Load CSV into Spark DataFrame | `src/main/scala/DiabetesPipeline.scala`: `spark.read...schema(schema).csv(dataPath)` |
| Identify and handle missing/invalid values | `results/data_quality.csv`; derived cleaned DataFrame and training-only `Imputer` |
| Identify eight features and `Outcome` target | Scala `features` and `label` declarations |
| MLlib vector format and scaling | `VectorAssembler` and `StandardScaler` in each pipeline |
| Three classifiers | Logistic Regression, Decision Tree, Random Forest in Scala pipeline |
| Training/test split and training | Seeded 80/20 `randomSplit`; `.fit(train)` for all three |
| Accuracy, precision, recall, F1 | Confusion-count calculations; `results/metrics.csv` |
| Performance comparison and best model | `results/metrics.csv`, `results/summary.txt`, `results/best_model.zip` |
| Predict unseen patient records | `results/test_predictions.csv`, `results/new_patient_predictions.csv` |
| Explain distributed Spark processing | `README.md` scalability section |
| Actual execution log and outputs | `logs/spark_execution.log`, `results/` |
| Screenshots of actual output reports | `screenshots/performance_comparison.png`, `screenshots/new_patient_predictions.png` |
| Brief interpretation | `results/INTERPRETATION.md` |

Verification performed after the final Spark run: original CSV SHA-256 and 768 × 9 shape matched the source record; every model's four metrics matched its saved confusion counts; the best-model confusion counts matched all 123 saved test predictions; all five examples belonged to the held-out set; and both screenshot files were present.
