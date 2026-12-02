from pathlib import Path
import pandas as pd
import sys

ROOT = Path(__file__).resolve().parents[1]

FILES = {
    "benchmark": ROOT / "results/raw/benchmark_results.csv",
    "ontology_validation": ROOT / "results/raw/ontology_validation.csv"
}

def main():
    print("OWLBench Java result checker")
    print("============================")

    missing = [str(p) for p in FILES.values() if not p.exists()]

    if missing:
        print("\nWaiting for friend’s Java output.")
        for path in missing:
            print("NOT YET AVAILABLE:", path)
        print("\nNo measurements have been analysed.")
        return 0

    benchmark = pd.read_csv(FILES["benchmark"])
    validation = pd.read_csv(FILES["ontology_validation"])

    required_benchmark = {
        "ontology_id", "reasoner", "run_id", "load_ms",
        "consistency_ms", "classification_ms",
        "peak_memory_mb", "status"
    }

    required_validation = {
        "ontology_id", "reasoner", "load_status",
        "owl2_el_conforms", "owl2_dl_conforms",
        "consistency_status", "validation_error"
    }

    for name, df, required in [
        ("benchmark", benchmark, required_benchmark),
        ("ontology_validation", validation, required_validation)
    ]:
        missing_columns = required - set(df.columns)

        if missing_columns:
            print(f"\nFAIL: {name} missing columns: {sorted(missing_columns)}")
            sys.exit(1)

        print(f"PASS: {name} schema")

    print("\nBenchmark rows:", len(benchmark))
    print("Validation rows:", len(validation))
    print("Benchmark statuses:")
    print(benchmark["status"].value_counts(dropna=False).to_string())

    print("\nConsistency statuses:")
    print(validation["consistency_status"].value_counts(dropna=False).to_string())

    print("\nOWL 2 EL profile outcomes:")
    print(validation["owl2_el_conforms"].value_counts(dropna=False).to_string())

    print("\nOWL 2 DL profile outcomes:")
    print(validation["owl2_dl_conforms"].value_counts(dropna=False).to_string())

    print("\nSchema checks passed. Review statuses before analysis.")

if __name__ == "__main__":
    main()
