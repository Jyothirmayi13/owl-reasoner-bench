
package org.owlbench.ontology;

import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import java.io.File;

public class OntologyLoader {

    public static void main(String[] args) throws Exception {

        String filePath = "ontology/synthetic/hierarchy/hierarchy_deep.owl";

        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();

        long startTime = System.nanoTime();

        OWLOntology ontology = manager.loadOntologyFromOntologyDocument(
                new File(filePath)
        );

        long endTime = System.nanoTime();

        System.out.println("Ontology Loaded Successfully!");
        System.out.println("--------------------------------");

        System.out.println("Classes: " +
                ontology.getClassesInSignature().size());

        System.out.println("Object Properties: " +
                ontology.getObjectPropertiesInSignature().size());

        System.out.println("Data Properties: " +
                ontology.getDataPropertiesInSignature().size());

        System.out.println("Individuals: " +
                ontology.getIndividualsInSignature().size());

        System.out.println("Loading Time: " +
                (endTime - startTime) / 1_000_000.0 + " ms");

        manager.removeOntology(ontology);
    }
}
