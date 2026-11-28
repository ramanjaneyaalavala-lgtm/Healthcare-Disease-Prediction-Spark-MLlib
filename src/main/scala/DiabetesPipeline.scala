import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Path, Paths}
import java.util.Locale

import org.apache.spark.ml.{Pipeline, PipelineModel}
import org.apache.spark.ml.classification.{DecisionTreeClassifier, LogisticRegression, RandomForestClassifier}
import org.apache.spark.ml.feature.{Imputer, StandardScaler, VectorAssembler}
import org.apache.spark.sql.{DataFrame, SparkSession}
import org.apache.spark.sql.functions._
import org.apache.spark.sql.types.{DoubleType, StructField, StructType}

object DiabetesPipeline {
  private val features = Array(
    "Pregnancies", "Glucose", "BloodPressure", "SkinThickness", "Insulin",
    "BMI", "DiabetesPedigreeFunction", "Age"
  )
  private val label = "Outcome"
  private val zeroMeansMissing = Set("Glucose", "BloodPressure", "SkinThickness", "Insulin", "BMI")
  private val schema = StructType((features :+ label).map(name => StructField(name, DoubleType, nullable = true)))

  private case class Score(name: String, accuracy: Double, precision: Double,
                           recall: Double, f1: Double, tp: Long, fp: Long,
                           tn: Long, fn: Long, model: PipelineModel)

  private def write(path: Path, content: String): Unit = {
    Files.createDirectories(path.getParent)
    Files.write(path, content.getBytes(StandardCharsets.UTF_8))
  }

  private def fmt(value: Double): String = String.format(Locale.ROOT, "%.6f", Double.box(value))

  private def invalid(name: String) = {
    val value = col(name)
    val missing = value.isNull || isnan(value)
    if (name == label) missing || !value.isin(0.0, 1.0)
    else if (zeroMeansMissing(name)) missing || value <= 0.0
    else if (name == "Age") missing || value <= 0.0
    else missing || value < 0.0
  }

  private def pipeline(name: String): Pipeline = {
    val imputed = features.map(_ + "_imputed")
    val imputer = new Imputer()
      .setInputCols(features)
      .setOutputCols(imputed)
      .setStrategy("median")
    val assembler = new VectorAssembler()
      .setInputCols(imputed)
      .setOutputCol("assembledFeatures")
      .setHandleInvalid("error")
    val scaler = new StandardScaler()
      .setInputCol("assembledFeatures")
      .setOutputCol("scaledFeatures")
      .setWithStd(true)
      .setWithMean(false)
    val classifier = name match {
      case "Logistic Regression" => new LogisticRegression()
        .setFeaturesCol("scaledFeatures").setLabelCol(label).setMaxIter(100)
      case "Decision Tree" => new DecisionTreeClassifier()
        .setFeaturesCol("scaledFeatures").setLabelCol(label).setMaxDepth(5).setSeed(42L)
      case "Random Forest" => new RandomForestClassifier()
        .setFeaturesCol("scaledFeatures").setLabelCol(label).setNumTrees(100)
        .setMaxDepth(5).setSeed(42L)
    }
    new Pipeline().setStages(Array(imputer, assembler, scaler, classifier))
  }

  private def evaluate(name: String, model: PipelineModel, test: DataFrame): Score = {
    val counts = model.transform(test)
      .groupBy(col(label), col("prediction")).count().collect()
      .map(row => ((row.getDouble(0).toInt, row.getDouble(1).toInt), row.getLong(2)))
      .toMap
    def count(actual: Int, predicted: Int): Long = counts.getOrElse((actual, predicted), 0L)
    val tp = count(1, 1)
    val fp = count(0, 1)
    val tn = count(0, 0)
    val fn = count(1, 0)
    val total = tp + fp + tn + fn
    require(total > 0, "The test set is empty")
    val accuracy = (tp + tn).toDouble / total
    val precision = if (tp + fp == 0) 0.0 else tp.toDouble / (tp + fp)
    val recall = if (tp + fn == 0) 0.0 else tp.toDouble / (tp + fn)
    val f1 = if (precision + recall == 0.0) 0.0 else 2 * precision * recall / (precision + recall)
    Score(name, accuracy, precision, recall, f1, tp, fp, tn, fn, model)
  }

  def main(args: Array[String]): Unit = {
    require(args.length == 2, "Usage: DiabetesPipeline <original-diabetes.csv> <results-directory>")
    val dataPath = args(0)
    val resultDir = Paths.get(args(1)).toAbsolutePath.normalize()
    Files.createDirectories(resultDir)

    val spark = SparkSession.builder().appName("Healthcare Disease Prediction Using Spark MLlib")
      .getOrCreate()
    spark.sparkContext.setLogLevel("WARN")
    import spark.implicits._

    val raw = spark.read.option("header", "true").option("mode", "FAILFAST")
      .schema(schema).csv(dataPath).cache()
    val rowCount = raw.count()
    require(rowCount == 768, s"Expected 768 original Kaggle records; found $rowCount")
    require(raw.columns.sameElements(features :+ label), "Kaggle column names or order differ")

    val quality = (features :+ label).map { name =>
      val row = raw.agg(
        sum(when(col(name).isNull || isnan(col(name)), 1).otherwise(0)).cast("long"),
        sum(when(invalid(name), 1).otherwise(0)).cast("long")
      ).first()
      (name, row.getLong(0), row.getLong(1))
    }
    write(resultDir.resolve("data_quality.csv"),
      "column,null_or_nan,invalid_including_null_or_nan\n" +
        quality.map { case (name, missing, bad) => s"$name,$missing,$bad" }.mkString("\n") + "\n")

    // The downloaded CSV is read only. Invalid measurements become null in a derived DataFrame.
    val cleaned = (features :+ label).foldLeft(raw) { (frame, name) =>
      frame.withColumn(name, when(invalid(name), lit(null).cast(DoubleType)).otherwise(col(name)))
    }.na.drop(Seq(label)).cache()
    val usableCount = cleaned.count()
    val Array(train, test) = cleaned.randomSplit(Array(0.8, 0.2), seed = 42L)
    train.cache()
    test.cache()
    val trainCount = train.count()
    val testCount = test.count()
    require(trainCount > 0 && testCount > 0, "Training or test split is empty")
    require(trainCount + testCount == usableCount, "Split lost records")

    val names = Seq("Logistic Regression", "Decision Tree", "Random Forest")
    val scores = names.map { name =>
      val model = pipeline(name).fit(train)
      evaluate(name, model, test)
    }
    val ranked = scores.sortBy(s => (-s.f1, -s.accuracy, s.name))
    val best = ranked.head
    val metricHeader = "model,accuracy,precision,recall,f1,tp,fp,tn,fn\n"
    val metricRows = scores.map { s =>
      s"${s.name},${fmt(s.accuracy)},${fmt(s.precision)},${fmt(s.recall)},${fmt(s.f1)},${s.tp},${s.fp},${s.tn},${s.fn}"
    }.mkString("\n")
    write(resultDir.resolve("metrics.csv"), metricHeader + metricRows + "\n")

    val predictions = best.model.transform(test)
      .select((features.map(col) ++ Array(col(label), col("prediction"), col("probability"))): _*)
      .orderBy(features.map(col): _*)
      .collect()
    val predictionHeader = (features ++ Array(label, "prediction", "probability_of_diabetes")).mkString(",") + "\n"
    val predictionRows = predictions.map { row =>
      val measurements = (0 until features.length).map { index =>
        if (row.isNullAt(index)) "" else row.getDouble(index).toString
      }
      val positiveProbability = row.getAs[org.apache.spark.ml.linalg.Vector]("probability")(1)
      (measurements ++ Seq(row.getDouble(features.length).toString,
        row.getDouble(features.length + 1).toString, fmt(positiveProbability))).mkString(",")
    }
    val withPrediction = predictions.zip(predictionRows)
    val exampleRows = (
      withPrediction.filter(_._1.getDouble(features.length + 1) == 0.0).take(3) ++
        withPrediction.filter(_._1.getDouble(features.length + 1) == 1.0).take(2)
    ).map(_._2)
    require(exampleRows.length == 5, "Expected five illustrative held-out records")
    write(resultDir.resolve("test_predictions.csv"), predictionHeader + predictionRows.mkString("\n") + "\n")
    // These five records were unseen during fitting; all values come from the held-out Kaggle rows.
    // Include both predicted classes so the examples show both possible status outputs.
    write(resultDir.resolve("new_patient_predictions.csv"),
      predictionHeader + exampleRows.mkString("\n") + "\n")
    best.model.write.overwrite().save(resultDir.resolve("best_model").toString)

    val summary = new StringBuilder
    summary.append(s"Original Kaggle records: $rowCount\n")
    summary.append(s"Usable records: $usableCount\n")
    summary.append(s"Training records: $trainCount\n")
    summary.append(s"Testing records: $testCount\n")
    summary.append("Positive class: Outcome=1; precision, recall and F1 use this class.\n")
    summary.append("Invalid zero measurements: Glucose, BloodPressure, SkinThickness, Insulin, BMI.\n")
    summary.append("Imputation: training-set median within each Spark ML Pipeline.\n")
    summary.append("Best model selection: highest positive-class F1, then accuracy.\n")
    summary.append(s"Best model: ${best.name}\n")
    summary.append("\nPerformance comparison:\n")
    summary.append(metricHeader)
    summary.append(metricRows).append("\n")
    summary.append("\nFive previously unseen held-out patient records:\n")
    summary.append(predictionHeader)
    summary.append(exampleRows.mkString("\n")).append("\n")
    write(resultDir.resolve("summary.txt"), summary.toString)
    println(summary.toString)
    raw.unpersist()
    cleaned.unpersist()
    train.unpersist()
    test.unpersist()
    spark.stop()
  }
}
