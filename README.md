# OWLBench
### An Empirical Benchmark of OWL 2 Reasoners Under Varying Ontology Structures

OWLBench is an experimental benchmarking project that investigates how ontology structure and logical expressivity influence the performance of OWL 2 reasoning systems.

The project compares three widely used OWL reasoners — **HermiT, ELK, and Openllet** — using controlled synthetic ontologies with different hierarchy structures, relationship densities, and logical constructs.

The central research question is:

> Does ontology structure influence reasoning performance beyond ontology size alone?

---

## Research Overview

OWL reasoners process ontologies to derive logical consequences, check consistency, and classify classes. However, reasoning performance can vary depending on the structure and expressivity of the ontology.

OWLBench creates controlled ontology datasets to study these differences.

The benchmark evaluates:

- Ontology loading time
- Reasoner initialization time
- Consistency checking time
- Class hierarchy classification time
- Heap memory usage
- Agreement between reasoner outputs

## Reasoners Compared

| Reasoner | Description |
|---|---|
| **HermiT** | OWL 2 DL reasoner based on hypertableau reasoning |
| **ELK** | Specialized reasoner for the OWL 2 EL profile |
| **Openllet** | OWL 2 reasoner based on the Pellet framework |

**Note:** ELK does not support every OWL 2 DL construct. Ontologies outside its supported profile are treated as profile-incompatible rather than as failed benchmark executions.

---

## Experimental Design

OWLBench uses eight synthetic ontologies divided into three experimental categories.

### 1. Hierarchy Structure

All three datasets contain 128 classes and 127 subclass relationships. Their hierarchy shapes differ.

| Dataset | Structure | Description |
|---|---|---|
| `hierarchy_shallow` | Shallow | Classes connected directly to a common parent |
| `hierarchy_balanced` | Balanced | Binary-tree-like class hierarchy |
| `hierarchy_deep` | Deep | Long chain of subclass relationships |

The purpose is to investigate how hierarchy shape and depth affect reasoning performance while keeping the class and subclass-edge counts constant.

### 2. Relationship Density

These datasets contain 120 individuals and three object properties, with different numbers of relationship assertions.

| Dataset | Assertions | Density |
|---|---:|---|
| `relationships_sparse` | 100 | Sparse |
| `relationships_medium` | 400 | Medium |
| `relationships_dense` | 800 | Dense |

The relationship generator distributes edges across individuals to avoid concentrating assertions on only a small subset of individuals.

### 3. Logical Expressivity

Two datasets are generated to investigate the effect of logical constructs.

| Dataset | Construct | OWL Profile |
|---|---|---|
| `expressivity_owl2_el` | Existential restrictions | OWL 2 EL |
| `expressivity_non_el` | Union class expressions | Outside OWL 2 EL |

Each dataset contains 40 generated logical expressions.

---

## Benchmark Workflow

The project follows this experimental pipeline:

1. Generate controlled synthetic OWL ontologies.
2. Validate ontology files and structural properties.
3. Validate OWL profile compatibility using the OWL API.
4. Execute reasoner benchmarks using Java.
5. Record timing and memory measurements.
6. Compare reasoner outputs.
7. Analyse benchmark results using Python.
8. Generate statistical summaries and visualizations.

### Performance Metrics

| Metric | Meaning |
|---|---|
| Ontology loading | Time required to load an ontology |
| Initialization | Time required to create a reasoner instance |
| Consistency checking | Time required to determine whether an ontology is consistent |
| Classification | Time required to compute the class hierarchy |
| Peak heap | Sampled JVM heap usage during benchmark execution |
| Reasoner agreement | Comparison of consistency and named-class hierarchy results |

**Measurement note:** The current heap measurement is sampled at JVM level, not isolated per reasoner. It should therefore be interpreted as an approximate process-level measurement rather than an exact per-reasoner memory footprint.

---

## Generated Results

The following figures are generated from the benchmark analysis pipeline.

### Consistency Checking Time

Compares the median consistency-checking time across ontology datasets. Error bars represent the interquartile range (IQR).

![Consistency Comparison](results/figures/consistency_comparison.png)

### Classification Time

Compares the time required by each reasoner to compute the class hierarchy.

![Classification Comparison](results/figures/classification_comparison.png)

### Heap Memory Usage

Shows the sampled peak JVM heap usage recorded during benchmark runs.

![Memory Comparison](results/figures/memory_comparison.png)

### Ontology Loading Time

Compares the time required to load each synthetic ontology.

![Ontology Loading](results/figures/ontology_loading.png)

---

## Repository Structure

```text
owl-reasoner-bench/
│
├── analysis/
│   ├── generate_ontologies.py
│   ├── validate_ontologies.py
│   ├── validate_java_results.py
│   ├── analyze.py
│   └── visualize.py
│
├── ontology/
│   └── synthetic/
│       ├── hierarchy/
│       ├── relationships/
│       ├── expressivity/
│       └── manifest.csv
│
├── src/
│   └── main/
│       └── java/
│           └── org/owlbench/benchmark/
│
├── results/
│   ├── raw/
│   ├── processed/
│   ├── figures/
│   └── archive/
│
├── pom.xml
└── README.md
```

### Directory Description

- `analysis/` — Python scripts for ontology generation, validation, statistical analysis, and visualization.
- `ontology/synthetic/` — Generated OWL ontology datasets and their manifest.
- `src/main/java/` — Java benchmark implementation using the OWL API and reasoner integrations.
- `results/raw/` — Raw benchmark measurements and validation outputs.
- `results/processed/` — Statistical summaries and processed CSV files.
- `results/figures/` — Generated benchmark plots.
- `results/archive/` — Archived experimental outputs.

---

## Technologies Used

| Technology | Purpose |
|---|---|
| Java | Benchmark execution |
| OWL API | Ontology loading and reasoning integration |
| HermiT | OWL reasoning |
| ELK | OWL 2 EL reasoning |
| Openllet | OWL reasoning |
| Python | Data analysis |
| RDFLib | Synthetic ontology generation and structural validation |
| Pandas | Data processing |
| NumPy | Numerical analysis |
| Matplotlib | Visualization |
| Maven | Java dependency management and build |

---

## Getting Started

### Prerequisites

- Python 3.10 or later
- Java 25 (as configured in the current Maven project)
- Apache Maven
- Git

### 1. Clone the Repository

```bash
git clone https://github.com/Jyothirmayi13/owl-reasoner-bench.git

cd owl-reasoner-bench
```

### 2. Install Python Dependencies

```bash
python3 -m pip install rdflib pandas numpy matplotlib
```

### 3. Generate Synthetic Ontologies

```bash
python3 analysis/generate_ontologies.py
```

This generates the eight synthetic ontology datasets and updates the dataset manifest.

### 4. Validate Ontologies

```bash
python3 analysis/validate_ontologies.py
```

This checks RDF parsing, ontology structure, class counts, relationship counts, and logical-expression counts.

OWL profile compatibility must additionally be checked using the OWL API.

### 5. Build the Java Project

```bash
mvn clean package
```

The Maven project includes the OWL API and the three reasoner dependencies.

Run the Java benchmark using the `BenchmarkRunner` entry point and its configured arguments.

### 6. Validate Benchmark Results

After the Java benchmark has produced the raw CSV files:

```bash
python3 analysis/validate_java_results.py
```

### 7. Analyse Results

```bash
python3 analysis/analyze.py
```

This generates processed CSV summaries, including per-ontology statistics, loading statistics, run status, outlier flags, and reasoner agreement.

### 8. Generate Figures

```bash
python3 analysis/visualize.py
```

Generated figures are saved in:

```text
results/figures/
```

---

## Reproducibility

OWLBench maintains separate datasets, raw measurements, processed results, and generated figures to support reproducibility and further analysis.

The synthetic ontology generator uses deterministic construction rules. Benchmark measurements should be interpreted in the context of the recorded runtime environment, JVM configuration, reasoner versions, and experimental settings.

Archived results are retained separately from subsequent experimental runs.

---

## Research Scope and Limitations

This project focuses on controlled synthetic ontology experiments rather than attempting to represent every real-world ontology.

Important limitations include:

- Synthetic datasets cannot capture the full complexity of real-world ontologies.
- Results depend on hardware, JVM configuration, and reasoner versions.
- ELK supports only its applicable OWL profile.
- Sampled JVM heap measurements are not exact per-reasoner memory measurements.
- Agreement checks compare selected consistency and named-class hierarchy results, not complete logical equivalence across all possible OWL entailments.

These limitations are considered when interpreting experimental findings.

---

## Project Status

OWLBench is an ongoing experimental research project.

The current repository contains synthetic ontology generation, structural validation, Java-based reasoner benchmarking, Python analysis, and generated visualizations. Further experimental runs and methodological refinements are part of the ongoing work.

---

## Contributors

Contributions to ontology generation, benchmark implementation, experimental analysis, and research documentation are part of this project.

---

## License

A license has not yet been specified. Please contact the repository maintainers before reusing or redistributing this work.
