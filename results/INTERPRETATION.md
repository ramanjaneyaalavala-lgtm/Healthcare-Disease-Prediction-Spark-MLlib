# Interpretation of the executed run

The authentic Kaggle CSV contains 768 rows. The fixed Spark split used 645 records for training and 123 for testing. The original CSV had no null or NaN values, but zero stood in for invalid medical measurements: 5 glucose, 35 blood pressure, 227 skin thickness, 374 insulin, and 11 BMI values. The pipeline converted these values to missing entries in an in-memory DataFrame and fitted median imputation on training records only.

| Classifier | Accuracy | Precision (class 1) | Recall (class 1) | F1 (class 1) |
| --- | ---: | ---: | ---: | ---: |
| Logistic Regression | 0.796748 | 0.781250 | 0.581395 | 0.666667 |
| Decision Tree | **0.804878** | 0.693878 | **0.790698** | **0.739130** |
| Random Forest | 0.780488 | 0.766667 | 0.534884 | 0.630137 |

The **Decision Tree** was selected because it had the highest held-out positive-class F1. It correctly identified 34 of 43 positive test records and missed 9; it also produced 15 false positives. Logistic Regression and Random Forest produced fewer false positives (7 each) but missed more positive records (18 and 20). Thus the Decision Tree gave the best balance under the project's F1 rule, with greater recall and lower precision than the other two models.

The five example predictions in `new_patient_predictions.csv` are real held-out Kaggle records, not added or fabricated training data. They show both possible predicted statuses. This small dataset and one test split do not establish clinical reliability; the project demonstrates Spark MLlib workflow and comparative evaluation.
