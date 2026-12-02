from pathlib import Path
import pandas as pd
import matplotlib.pyplot as plt
import numpy as np

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "results/processed"
FIG = ROOT / "results/figures"
FIG.mkdir(parents=True, exist_ok=True)

s = pd.read_csv(DATA / "per_ontology_summary.csv")
loading = pd.read_csv(DATA / "ontology_loading_summary.csv")

def plot_metric(metric, title, ylabel, filename, log=False):
    median = f"{metric}_median"
    q1 = f"{metric}_q1"
    q3 = f"{metric}_q3"

    data = s.dropna(subset=[median]).copy()
    ontologies = list(data["Ontology"].drop_duplicates())
    reasoners = list(data["Reasoner"].drop_duplicates())

    x = np.arange(len(ontologies))
    width = 0.8 / max(len(reasoners), 1)

    fig, ax = plt.subplots(figsize=(13, 6))

    for i, reasoner in enumerate(reasoners):
        subset = data[data["Reasoner"] == reasoner].set_index("Ontology")
        subset = subset.reindex(ontologies)

        values = subset[median].to_numpy(dtype=float)
        low = values - subset[q1].to_numpy(dtype=float)
        high = subset[q3].to_numpy(dtype=float) - values

        pos = x + (i - (len(reasoners)-1)/2) * width

        ax.bar(
            pos, values, width,
            label=reasoner,
            yerr=np.array([low, high]),
            capsize=3
        )

    ax.set_title(title)
    ax.set_ylabel(ylabel)
    ax.set_xticks(x)
    ax.set_xticklabels(ontologies, rotation=35, ha="right")
    ax.legend()
    ax.grid(axis="y", alpha=0.25)

    if log:
        ax.set_yscale("log")

    fig.tight_layout()
    fig.savefig(FIG / filename, dpi=300)
    plt.close(fig)

plot_metric(
    "Consistency_ms",
    "Consistency Checking Time by Ontology",
    "Median time (ms), error bars show IQR",
    "consistency_comparison.png",
    log=True
)

plot_metric(
    "Classification_ms",
    "Classification Time by Ontology",
    "Median time (ms), error bars show IQR",
    "classification_comparison.png",
    log=True
)

plot_metric(
    "Peak_Heap_MB",
    "Peak Heap Memory by Ontology",
    "Median peak heap (MB), error bars show IQR",
    "memory_comparison.png"
)

fig, ax = plt.subplots(figsize=(11, 6))
ax.bar(
    loading["Ontology_Name"],
    loading["median_ms"],
    yerr=loading["std_ms"],
    capsize=4
)
ax.set_title("Ontology Loading Time")
ax.set_ylabel("Loading time (ms)")
ax.set_xticks(range(len(loading)))
ax.set_xticklabels(loading["Ontology_Name"], rotation=35, ha="right")
ax.grid(axis="y", alpha=0.25)
fig.tight_layout()
fig.savefig(FIG / "ontology_loading.png", dpi=300)
plt.close(fig)

print("Figures generated in:", FIG)
for p in sorted(FIG.glob("*.png")):
    print(p.name)
