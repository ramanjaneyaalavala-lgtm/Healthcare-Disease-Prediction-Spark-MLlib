ThisBuild / scalaVersion := "2.12.18"
ThisBuild / version := "1.0.0"

name := "healthcare-disease-prediction-spark-mllib"

libraryDependencies ++= Seq(
  "org.apache.spark" %% "spark-sql" % "3.5.7",
  "org.apache.spark" %% "spark-mllib" % "3.5.7"
)

Compile / unmanagedSources += (baseDirectory.value / ".." / "DiabetesPipeline.scala")
