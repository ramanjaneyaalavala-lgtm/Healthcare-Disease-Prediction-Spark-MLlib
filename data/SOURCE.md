# Dataset source and integrity

- Dataset: **Pima Indians Diabetes Database** on Kaggle.
- Kaggle account / dataset uploader: **PAVAN KUMAR D** (`mragpavank`). The Pima Indians Diabetes Dataset originated from the National Institute of Diabetes and Digestive and Kidney Diseases; the Kaggle account is the owner of this downloadable Kaggle copy.
- Canonical dataset reference: `mragpavank/diabetes`.
- Source page: <https://www.kaggle.com/datasets/mragpavank/diabetes>
- Direct Kaggle API download: <https://www.kaggle.com/api/v1/datasets/download/mragpavank/diabetes>
- Original file in archive: `diabetes.csv` (23,873 bytes).
- Original shape: **768 records × 9 columns** (8 features and 1 target).
- Original columns, in order: `Pregnancies`, `Glucose`, `BloodPressure`, `SkinThickness`, `Insulin`, `BMI`, `DiabetesPedigreeFunction`, `Age`, `Outcome`.
- Downloaded ZIP SHA-256: `aa4135049dfa67841ca73a2b842041531e7b223035f31a926dd73dca0e815078`.
- Extracted CSV SHA-256: `698c203a14aa31941d2251175330c9199f3ccdb31597abbba2a3e35416257a72`.

The file was downloaded directly from Kaggle with:

```bash
curl -L --fail --silent --show-error \
  'https://www.kaggle.com/api/v1/datasets/download/mragpavank/diabetes' \
  -o data/original/kaggle_mragpavank_diabetes.zip
unzip -p data/original/kaggle_mragpavank_diabetes.zip diabetes.csv \
  > data/original/diabetes.csv
```

The ZIP and its extracted CSV are both preserved in `data/original/`. The pipeline reads this CSV and creates an in-memory cleaned DataFrame. It never edits the downloaded file.
