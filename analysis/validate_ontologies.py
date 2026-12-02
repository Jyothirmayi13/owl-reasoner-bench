from pathlib import Path
import csv
import sys
from rdflib import Graph, RDF, RDFS, OWL

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / "ontology/synthetic/manifest.csv"

def fail(message):
    print("FAIL:", message)
    return False

def count_type(g, cls):
    return len(set(g.subjects(RDF.type, cls)))

def validate():
    if not MANIFEST.exists():
        return fail("Manifest does not exist")

    with MANIFEST.open(newline="", encoding="utf-8") as f:
        rows = list(csv.DictReader(f))

    if len(rows) != 8:
        return fail(f"Expected 8 manifest entries, found {len(rows)}")

    graphs = {}

    print("===== FILE AND RDF VALIDATION =====")

    for row in rows:
        ontology_id = row["ontology_id"]
        path = ROOT / row["file"]

        if not path.exists():
            return fail(f"Missing file: {path}")

        g = Graph()

        try:
            g.parse(str(path), format="xml")
        except Exception as e:
            return fail(f"Cannot parse {ontology_id}: {e}")

        graphs[ontology_id] = g

        checks = {
            "triples": len(g),
            "classes": count_type(g, OWL.Class),
            "object_properties": count_type(g, OWL.ObjectProperty),
            "individuals": count_type(g, OWL.NamedIndividual),
            "subclass_axioms": len(list(g.triples((None, RDFS.subClassOf, None))))
        }

        for field, actual in checks.items():
            expected = int(row[field])
            if actual != expected:
                return fail(
                    f"{ontology_id}: {field} expected {expected}, got {actual}"
                )

        print(f"PASS: {ontology_id}")

    print("\n===== HIERARCHY VALIDATION =====")

    hierarchy = [
        graphs["hierarchy_shallow"],
        graphs["hierarchy_balanced"],
        graphs["hierarchy_deep"]
    ]

    for g in hierarchy:
        if count_type(g, OWL.Class) != 128:
            return fail("Hierarchy class count mismatch")
        if len(list(g.triples((None, RDFS.subClassOf, None)))) != 127:
            return fail("Hierarchy edge count mismatch")

    print("PASS: All hierarchy cases have 128 classes and 127 edges")

    print("\n===== RELATIONSHIP VALIDATION =====")

    expected_edges = {
        "relationships_sparse": 100,
        "relationships_medium": 400,
        "relationships_dense": 800
    }

    for name, expected in expected_edges.items():
        g = graphs[name]
        properties = set(g.subjects(RDF.type, OWL.ObjectProperty))
        actual = sum(
            1 for s, p, o in g
            if p in properties
        )

        if actual != expected:
            return fail(f"{name}: expected {expected} assertions, got {actual}")

        print(f"PASS: {name} has {actual} relationship assertions")

    print("\n===== EXPRESSIVITY STRUCTURE VALIDATION =====")

    el = graphs["expressivity_owl2_el"]
    non_el = graphs["expressivity_non_el"]

    el_restrictions = len(list(el.triples((None, OWL.someValuesFrom, None))))
    non_el_unions = len(list(non_el.triples((None, OWL.unionOf, None))))

    if el_restrictions != 40:
        return fail(f"Expected 40 existential restrictions, got {el_restrictions}")

    if non_el_unions != 40:
        return fail(f"Expected 40 union expressions, got {non_el_unions}")

    print(f"PASS: OWL 2 EL dataset has {el_restrictions} existential restrictions")
    print(f"PASS: Non-EL dataset has {non_el_unions} union expressions")

    print("\n===================================")
    print("ALL STRUCTURAL VALIDATION CHECKS PASSED")
    print("Ontologies:", len(rows))
    print("===================================")

    print("\nNOTE: OWL profile conformance and logical consistency")
    print("must still be verified using the OWL API.")

    return True

if __name__ == "__main__":
    sys.exit(0 if validate() else 1)
