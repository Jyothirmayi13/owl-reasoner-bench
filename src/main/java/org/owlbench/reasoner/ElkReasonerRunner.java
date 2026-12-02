
package org.owlbench.reasoner;

import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.semanticweb.owlapi.reasoner.OWLReasonerFactory;
import org.semanticweb.elk.owlapi.ElkReasonerFactory;

import java.io.File;

public class ElkReasonerRunner {

    public static void main(String[] args) throws Exception {

        String filePath =
                "ontology/synthetic/expressivity/expressivity_owl2_el.owl";

        OWLOntologyManager manager =
                OWLManager.createOWLOntologyManager();

        OWLOntology ontology =
                manager.loadOntologyFromOntologyDocument(
                        new File(filePath)
                );

        OWLReasonerFactory factory =
                new ElkReasonerFactory();

        System.out.println("ELK Reasoner Benchmark");
        System.out.println("------------------------------");

        OWLReasoner reasoner = factory.createReasoner(ontology);

        long start = System.nanoTime();

        boolean consistent = reasoner.isConsistent();

        long end = System.nanoTime();

        System.out.println("Ontology: " + filePath);
        System.out.println("Consistent: " + consistent);

        System.out.printf(
                "Consistency Checking Time: %.3f ms%n",
                (end - start) / 1_000_000.0
        );

        reasoner.dispose();
        manager.removeOntology(ontology);
    }
}
