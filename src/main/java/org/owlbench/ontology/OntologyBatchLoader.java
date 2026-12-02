
package org.owlbench.ontology;

import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public class OntologyBatchLoader {

    public static void main(String[] args) throws Exception {

        Path root = Path.of("ontology/synthetic");

        List<Path> files;

        try (Stream<Path> paths = Files.walk(root)) {
            files = paths
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".owl"))
                    .sorted()
                    .toList();
        }

        int successful = 0;
        int failed = 0;

        System.out.println("OWL ONTOLOGY BATCH LOADER");
        System.out.println("================================");

        for (Path file : files) {

            OWLOntologyManager manager =
                    OWLManager.createOWLOntologyManager();

            try {
                long start = System.nanoTime();

                OWLOntology ontology =
                        manager.loadOntologyFromOntologyDocument(
                                file.toFile()
                        );

                long end = System.nanoTime();

                double loadTime = (end - start) / 1_000_000.0;

                System.out.println("\nFile: " + file);
                System.out.println("Classes: " +
                        ontology.getClassesInSignature().size());
                System.out.println("Object Properties: " +
                        ontology.getObjectPropertiesInSignature().size());
                System.out.println("Data Properties: " +
                        ontology.getDataPropertiesInSignature().size());
                System.out.println("Individuals: " +
                        ontology.getIndividualsInSignature().size());
                System.out.printf("Loading Time: %.3f ms%n", loadTime);

                successful++;

            } catch (Exception e) {

                System.out.println("\nFAILED: " + file);
                System.out.println("Reason: " + e.getMessage());

                failed++;

            } finally {
                manager.clearOntologies();
            }
        }

        System.out.println("\n================================");
        System.out.println("BATCH SUMMARY");
        System.out.println("Total files: " + files.size());
        System.out.println("Successful: " + successful);
        System.out.println("Failed: " + failed);
    }
}
