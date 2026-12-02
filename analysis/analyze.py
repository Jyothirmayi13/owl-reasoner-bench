from pathlib import Path
import pandas as pd
import numpy as np

ROOT = Path(__file__).resolve().parents[1]
RAW = ROOT / "results/raw"
OUT = ROOT / "results/processed"
OUT.mkdir(parents=True, exist_ok=True)

b = pd.read_csv(RAW / "benchmark_results.csv")
v = pd.read_csv(RAW / "ontology_validation.csv")
c = pd.read_csv(RAW / "reasoner_comparison.csv")

metrics = [
    "Consistency_ms",
    "Classification_ms",
    "Peak_Heap_MB"
]

b["Ontology_Name"] = b["Ontology"].str.split("/").str[-1]

reasoners = b[b["Reasoner"] != "ONTOLOGY_LOAD"].copy()
loading = b[b["Reasoner"] == "ONTOLOGY_LOAD"].copy()

# Run status
reasoners.groupby(["Reasoner", "Status"]).size().rename(
    "Runs"
).reset_index().to_csv(OUT / "run_status.csv", index=False)

# Per-ontology statistics
rows = []

for (ontology, reasoner), group in reasoners.groupby(
    ["Ontology_Name", "Reasoner"]
):
    row = {"Ontology": ontology, "Reasoner": reasoner}

    for metric in metrics:
        x = group[metric].dropna()
        row[f"{metric}_median"] = x.median()
        row[f"{metric}_q1"] = x.quantile(0.25)
        row[f"{metric}_q3"] = x.quantile(0.75)
        row[f"{metric}_mean"] = x.mean()
        row[f"{metric}_std"] = x.std()
        row[f"{metric}_n"] = len(x)

    rows.append(row)

summary = pd.DataFrame(rows)
summary.to_csv(OUT / "per_ontology_summary.csv", index=False)

# Independent ontology loading statistics
load_summary = loading.groupby("Ontology_Name")[
    "Ontology_Loading_ms"
].agg(
    trials="count",
    median_ms="median",
    mean_ms="mean",
    std_ms="std",
    min_ms="min",
    max_ms="max"
).reset_index()

load_summary.to_csv(
    OUT / "ontology_loading_summary.csv", index=False
)

# IQR outlier flags; original measurements are retained.
outliers = []

for (ontology, reasoner), group in reasoners.groupby(
    ["Ontology_Name", "Reasoner"]
):
    for metric in metrics:
        x = group[metric].dropna()
        if len(x) < 4:
            continue

        q1, q3 = x.quantile([0.25, 0.75])
        iqr = q3 - q1

        for _, r in group.iterrows():
            value = r[metric]
            if pd.notna(value) and (
                value < q1 - 1.5 * iqr or value > q3 + 1.5 * iqr
            ):
                outliers.append({
                    "Ontology": ontology,
                    "Reasoner": reasoner,
                    "Metric": metric,
                    "Trial": r["Trial"],
                    "Value": value
                })

pd.DataFrame(outliers).to_csv(
    OUT / "outlier_flags.csv", index=False
)

# Reasoner agreement
c.groupby(
    ["Reasoner_A", "Reasoner_B", "Comparison_Status"]
).size().rename("Comparisons").reset_index().to_csv(
    OUT / "reasoner_agreement_summary.csv", index=False
)

# Profile validation
v.to_csv(OUT / "profile_validation_summary.csv", index=False)

# Overall descriptive statistics
reasoners.groupby("Reasoner")[metrics].agg(
    ["count", "median", "mean", "std"]
).to_csv(OUT / "overall_reasoner_summary.csv")

print("OWLBench analysis completed.")
print("Reasoner runs:", len(reasoners))
print("Ontology loading runs:", len(loading))
print("Comparison records:", len(c))
print("Outlier flags:", len(outliers))
print("\nPer-ontology summary:")
print(summary[[
    "Ontology", "Reasoner",
    "Consistency_ms_median",
    "Classification_ms_median",
    "Peak_Heap_MB_median"
]].to_string(index=False))
print("\nGenerated files:")
for f in sorted(OUT.glob("*.csv")):
    print(f.name)
