from pathlib import Path
from rdflib import Graph, Namespace, RDF, RDFS, OWL, URIRef, BNode, Literal
from rdflib.collection import Collection
import csv

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "ontology" / "synthetic"

EX = Namespace("http://owlbench.org/ontology/")
MANIFEST = []

def new_graph(name):
    g = Graph()
    g.bind("owl", OWL)
    g.bind("rdf", RDF)
    g.bind("rdfs", RDFS)
    g.bind("ex", EX)
    ontology = EX[name]
    g.add((ontology, RDF.type, OWL.Ontology))
    g.add((ontology, RDFS.label, Literal(name)))
    return g

def save(g, category, name, description):
    folder = OUT / category
    folder.mkdir(parents=True, exist_ok=True)
    path = folder / f"{name}.owl"
    g.serialize(destination=str(path), format="xml")

    classes = len(set(g.subjects(RDF.type, OWL.Class)))
    properties = len(set(g.subjects(RDF.type, OWL.ObjectProperty)))
    individuals = len(set(g.subjects(RDF.type, OWL.NamedIndividual)))
    subclass_axioms = len(list(g.triples((None, RDFS.subClassOf, None))))

    MANIFEST.append({
        "ontology_id": name,
        "category": category,
        "description": description,
        "file": str(path.relative_to(ROOT)),
        "triples": len(g),
        "classes": classes,
        "object_properties": properties,
        "individuals": individuals,
        "subclass_axioms": subclass_axioms
    })
    print(f"Created: {path.relative_to(ROOT)} | triples={len(g)}")

# --------------------------------------------------
# EXPERIMENT 1: HIERARCHY STRUCTURE
# Same 128 classes and 127 subclass relationships.
# --------------------------------------------------

def generate_hierarchy(shape, n=128):
    name = f"hierarchy_{shape}"
    g = new_graph(name)

    classes = [EX[f"{name}_C{i:03d}"] for i in range(n)]

    for cls in classes:
        g.add((cls, RDF.type, OWL.Class))

    for i in range(1, n):
        if shape == "shallow":
            parent = 0
        elif shape == "deep":
            parent = i - 1
        elif shape == "balanced":
            parent = (i - 1) // 2
        else:
            raise ValueError(shape)

        g.add((classes[i], RDFS.subClassOf, classes[parent]))

    save(
        g, "hierarchy", name,
        f"{shape} hierarchy; {n} classes and {n-1} subclass edges"
    )

for shape in ["shallow", "balanced", "deep"]:
    generate_hierarchy(shape)

# --------------------------------------------------
# EXPERIMENT 2: OBJECT PROPERTY RELATIONSHIP DENSITY
# Same 120 individuals and 3 object properties.
# Only the number of assertions changes.
# --------------------------------------------------


def generate_relationships(level, edge_count, n=120):
    name = f"relationships_{level}"
    g = new_graph(name)

    person = EX[f"{name}_Person"]
    g.add((person, RDF.type, OWL.Class))

    properties = [EX[f"{name}_related{i}"] for i in range(3)]

    for prop in properties:
        g.add((prop, RDF.type, OWL.ObjectProperty))
        g.add((prop, RDFS.domain, person))
        g.add((prop, RDFS.range, person))

    individuals = [EX[f"{name}_I{i:03d}"] for i in range(n)]

    for individual in individuals:
        g.add((individual, RDF.type, OWL.NamedIndividual))
        g.add((individual, RDF.type, person))

    # Distribute edges across individuals using a deterministic
    # permutation. Increase the number of relationship rounds
    # while keeping the degree distribution as balanced as possible.
    for k in range(edge_count):
        round_index = k // n
        position = k % n

        source_index = (position * 37) % n
        target_index = (source_index + round_index + 1) % n

        prop = properties[k % len(properties)]

        g.add((
            individuals[source_index],
            prop,
            individuals[target_index]
        ))

    save(
        g, "relationships", name,
        f"{level} density; {n} individuals and {edge_count} assertions"
    )

# Generate all three relationship-density datasets.
generate_relationships("sparse", 100)
generate_relationships("medium", 400)
generate_relationships("dense", 800)

# --------------------------------------------------
# EXPERIMENT 3: LOGICAL EXPRESSIVITY
# EL case uses existential restrictions.
# Non-EL case uses class unions.
# --------------------------------------------------

def generate_expressivity(kind, n=40):
    name = f"expressivity_{kind}"
    g = new_graph(name)

    for i in range(n):
        cls = EX[f"{name}_C{i:03d}"]
        filler = EX[f"{name}_F{i:03d}"]
        prop = EX[f"{name}_property{i:03d}"]

        g.add((cls, RDF.type, OWL.Class))
        g.add((filler, RDF.type, OWL.Class))
        g.add((prop, RDF.type, OWL.ObjectProperty))

        if kind == "owl2_el":
            restriction = BNode()
            g.add((restriction, RDF.type, OWL.Restriction))
            g.add((restriction, OWL.onProperty, prop))
            g.add((restriction, OWL.someValuesFrom, filler))
            g.add((cls, RDFS.subClassOf, restriction))

        elif kind == "non_el":
            alternative = EX[f"{name}_Alternative{i:03d}"]
            g.add((alternative, RDF.type, OWL.Class))

            union_node = BNode()
            list_node = BNode()

            g.add((union_node, RDF.type, OWL.Class))
            g.add((union_node, OWL.unionOf, list_node))
            Collection(g, list_node, [filler, alternative])

            g.add((cls, OWL.equivalentClass, union_node))

        else:
            raise ValueError(kind)

    save(
        g, "expressivity", name,
        "Existential restrictions (OWL 2 EL)"
        if kind == "owl2_el"
        else "Union class expressions (outside OWL 2 EL)"
    )

generate_expressivity("owl2_el")
generate_expressivity("non_el")

# --------------------------------------------------
# WRITE DATASET MANIFEST
# --------------------------------------------------

manifest_path = ROOT / "ontology" / "synthetic" / "manifest.csv"

with manifest_path.open("w", newline="", encoding="utf-8") as f:
    writer = csv.DictWriter(f, fieldnames=MANIFEST[0].keys())
    writer.writeheader()
    writer.writerows(MANIFEST)

print("\n========================================")
print("ONTOLOGY GENERATION COMPLETED")
print("Total ontologies:", len(MANIFEST))
print("Manifest:", manifest_path)
print("========================================")
