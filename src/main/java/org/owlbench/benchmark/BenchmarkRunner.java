package org.owlbench.benchmark;

import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.profiles.OWL2ELProfile;
import org.semanticweb.owlapi.profiles.OWL2DLProfile;
import org.semanticweb.owlapi.profiles.OWLProfileReport;
import org.semanticweb.owlapi.reasoner.*;
import org.semanticweb.HermiT.Reasoner;
import org.semanticweb.elk.owlapi.ElkReasonerFactory;
import openllet.owlapi.OpenlletReasonerFactory;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

public class BenchmarkRunner {

    private static final Path ONTOLOGY_DIR = Path.of("ontology/synthetic");
    private static final Path RESULTS_DIR = Path.of("results/raw");
    private static final Path BENCHMARK_OUTPUT = RESULTS_DIR.resolve("benchmark_results.csv");
    private static final Path VALIDATION_OUTPUT = RESULTS_DIR.resolve("ontology_validation.csv");
    private static final Path COMPARISON_OUTPUT = RESULTS_DIR.resolve("reasoner_comparison.csv");

    private static final int WARMUP_RUNS = 3;
    private static final int MEASURED_RUNS = 10;
    private static final long RANDOM_SEED = 20261202L;
    private static final long MEMORY_SAMPLE_INTERVAL_MS = 5L;

    private record ReasonerSpec(String name, OWLReasonerFactory factory) {}

    private record TrialResult(
            boolean consistent,
            Set<String> inferredHierarchy,
            String status) {}

    private static final class PeakHeapSampler implements AutoCloseable {
        private final ScheduledExecutorService scheduler;
        private final AtomicLong peakBytes = new AtomicLong();
        private final MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();

        PeakHeapSampler() {
            sample();
            scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread thread = new Thread(r, "heap-peak-sampler");
                thread.setDaemon(true);
                return thread;
            });
            scheduler.scheduleAtFixedRate(
                    this::sample,
                    MEMORY_SAMPLE_INTERVAL_MS,
                    MEMORY_SAMPLE_INTERVAL_MS,
                    TimeUnit.MILLISECONDS);
        }

        private void sample() {
            MemoryUsage usage = memoryBean.getHeapMemoryUsage();
            if (usage != null) {
                peakBytes.accumulateAndGet(usage.getUsed(), Math::max);
            }
        }

        double peakMB() {
            sample();
            return peakBytes.get() / (1024.0 * 1024.0);
        }

        @Override
        public void close() {
            scheduler.shutdownNow();
            sample();
        }
    }

    public static void main(String[] args) throws Exception {
        List<Path> ontologies;
        try (Stream<Path> paths = Files.walk(ONTOLOGY_DIR)) {
            ontologies = paths
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().toLowerCase(Locale.ROOT).endsWith(".owl"))
                    .sorted()
                    .toList();
        }

        Files.createDirectories(RESULTS_DIR);

        List<String> benchmarkRows = new ArrayList<>();
        benchmarkRows.add(
                "Ontology,Reasoner,Trial,Status,Consistent,Ontology_Loading_ms," +
                "Initialization_ms,Consistency_ms,Classification_ms,Peak_Heap_MB,Error");

        List<String> validationRows = new ArrayList<>();
        validationRows.add(
                "Ontology,OWL2_EL_In_Profile,OWL2_DL_In_Profile," +
                "OWL2_EL_Violations,OWL2_DL_Violations");

        List<String> comparisonRows = new ArrayList<>();
        comparisonRows.add(
                "Ontology,Trial,Reasoner_A,Reasoner_B,Consistency_Match," +
                "Classification_Match,Comparison_Status");

        Map<String, Map<String, Map<Integer, TrialResult>>> allResults = new TreeMap<>();
        Random random = new Random(RANDOM_SEED);

        ReasonerSpec hermit = new ReasonerSpec(
                "HermiT", new Reasoner.ReasonerFactory());
        ReasonerSpec elk = new ReasonerSpec(
                "ELK", new ElkReasonerFactory());
        ReasonerSpec openllet = new ReasonerSpec(
                "Openllet", new OpenlletReasonerFactory());

        System.out.println("OWL REASONER BENCHMARK");
        System.out.println("Ontologies: " + ontologies.size());
        System.out.println("Warm-ups: " + WARMUP_RUNS);
        System.out.println("Measured trials: " + MEASURED_RUNS);

        for (Path path : ontologies) {
            String ontologyName = path.toString().replace('\\', '/');
            System.out.println("\nOntology: " + ontologyName);

            // Ontology loading is measured independently from reasoner execution.
            measureOntologyLoading(path, ontologyName, benchmarkRows);

            OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
            try {
                OWLOntology ontology =
                        manager.loadOntologyFromOntologyDocument(path.toFile());

                OWLProfileReport elReport =
                        new OWL2ELProfile().checkOntology(ontology);
                OWLProfileReport dlReport =
                        new OWL2DLProfile().checkOntology(ontology);

                validationRows.add(csv(ontologyName) + "," +
                        elReport.isInProfile() + "," +
                        dlReport.isInProfile() + "," +
                        csv(violations(elReport)) + "," +
                        csv(violations(dlReport)));

                List<ReasonerSpec> eligibleSpecs = new ArrayList<>();
                eligibleSpecs.add(hermit);
                eligibleSpecs.add(openllet);

                if (elReport.isInProfile()) {
                    eligibleSpecs.add(elk);
                } else {
                    for (int trial = 1; trial <= MEASURED_RUNS; trial++) {
                        benchmarkRows.add(csv(ontologyName) +
                                ",ELK," + trial + ",SKIPPED_PROFILE,,," +
                                ",,,," + csv("Outside OWL 2 EL profile"));
                    }
                    System.out.println("ELK skipped: outside OWL 2 EL profile");
                }

                Map<String, Map<Integer, TrialResult>> ontologyResults =
                        new TreeMap<>();
                allResults.put(ontologyName, ontologyResults);

                List<ReasonerSpec> warmupOrder = new ArrayList<>(eligibleSpecs);
                Collections.shuffle(warmupOrder, random);
                for (ReasonerSpec spec : warmupOrder) {
                    warmup(ontology, spec);
                }

                for (int trial = 1; trial <= MEASURED_RUNS; trial++) {
                    List<ReasonerSpec> order = new ArrayList<>(eligibleSpecs);
                    Collections.shuffle(order, random);

                    for (ReasonerSpec spec : order) {
                        TrialResult result = measureReasoner(
                                ontology, ontologyName, spec, trial, benchmarkRows);
                        ontologyResults
                                .computeIfAbsent(spec.name(), ignored -> new TreeMap<>())
                                .put(trial, result);
                    }
                }
            } catch (Exception e) {
                System.err.println("Ontology failed: " + e);
                benchmarkRows.add(csv(ontologyName) +
                        ",ALL,0,LOAD_ERROR,,,,,,," + csv(e.toString()));
                validationRows.add(csv(ontologyName) +
                        ",ERROR,ERROR," + csv(e.toString()) + "," + csv(e.toString()));
            } finally {
                manager.clearOntologies();
            }
        }

        compareReasoners(allResults, comparisonRows);

        Files.write(BENCHMARK_OUTPUT, benchmarkRows);
        Files.write(VALIDATION_OUTPUT, validationRows);
        Files.write(COMPARISON_OUTPUT, comparisonRows);

        System.out.println("\nBENCHMARK COMPLETED");
        System.out.println("Benchmark results: " + BENCHMARK_OUTPUT);
        System.out.println("Ontology validation: " + VALIDATION_OUTPUT);
        System.out.println("Reasoner comparison: " + COMPARISON_OUTPUT);
    }

    private static void measureOntologyLoading(
            Path path, String ontologyName, List<String> rows) {
        for (int trial = 1; trial <= MEASURED_RUNS; trial++) {
            OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
            try {
                long start = System.nanoTime();
                manager.loadOntologyFromOntologyDocument(path.toFile());
                long end = System.nanoTime();
                double loadingMs = (end - start) / 1_000_000.0;

                rows.add(csv(ontologyName) + ",ONTOLOGY_LOAD," + trial +
                        ",SUCCESS,, " + loadingMs + ",,,,,");
                System.out.printf("Ontology load trial %d: %.3f ms%n",
                        trial, loadingMs);
            } catch (Exception e) {
                rows.add(csv(ontologyName) + ",ONTOLOGY_LOAD," + trial +
                        ",ERROR,,,,,," + csv(e.toString()));
                System.err.println("Ontology loading trial failed: " + e);
            } finally {
                manager.clearOntologies();
            }
        }
    }

    private static String violations(OWLProfileReport report) {
        StringJoiner joiner = new StringJoiner(" | ");
        report.getViolations().forEach(v -> joiner.add(v.toString()));
        return joiner.toString();
    }

    private static void warmup(OWLOntology ontology, ReasonerSpec spec) {
        System.out.println("Warming up " + spec.name());
        for (int i = 1; i <= WARMUP_RUNS; i++) {
            OWLReasoner reasoner = null;
            try {
                reasoner = spec.factory().createReasoner(ontology);
                reasoner.isConsistent();
                if (reasoner.getPrecomputableInferenceTypes()
                        .contains(InferenceType.CLASS_HIERARCHY)) {
                    reasoner.precomputeInferences(InferenceType.CLASS_HIERARCHY);
                }
                System.out.println(spec.name() + " warm-up " + i + " completed");
            } catch (Exception e) {
                System.err.println(spec.name() + " warm-up " + i + " failed: " + e);
            } finally {
                if (reasoner != null) reasoner.dispose();
            }
        }
    }

    private static TrialResult measureReasoner(
            OWLOntology ontology,
            String ontologyName,
            ReasonerSpec spec,
            int trial,
            List<String> rows) {

        OWLReasoner reasoner = null;
        double initMs = 0.0;
        double consistencyMs = 0.0;
        double classificationMs = 0.0;
        double peakHeapMB = 0.0;
        Boolean consistent = null;
        Set<String> hierarchy = Set.of();

        try (PeakHeapSampler sampler = new PeakHeapSampler()) {
            long initStart = System.nanoTime();
            reasoner = spec.factory().createReasoner(ontology);
            long initEnd = System.nanoTime();
            initMs = (initEnd - initStart) / 1_000_000.0;

            long consistencyStart = System.nanoTime();
            consistent = reasoner.isConsistent();
            long consistencyEnd = System.nanoTime();
            consistencyMs = (consistencyEnd - consistencyStart) / 1_000_000.0;

            if (consistent &&
                    reasoner.getPrecomputableInferenceTypes()
                            .contains(InferenceType.CLASS_HIERARCHY)) {
                long classificationStart = System.nanoTime();
                reasoner.precomputeInferences(InferenceType.CLASS_HIERARCHY);
                long classificationEnd = System.nanoTime();
                classificationMs =
                        (classificationEnd - classificationStart) / 1_000_000.0;
                hierarchy = hierarchySignature(ontology, reasoner);
            }

            peakHeapMB = sampler.peakMB();

            rows.add(csv(ontologyName) + "," + spec.name() + "," + trial +
                    ",SUCCESS," + consistent + ",," + initMs + "," +
                    consistencyMs + "," + classificationMs + "," +
                    peakHeapMB + ",");

            System.out.printf(
                    "%s trial %d | consistent=%s | init=%.3f ms | " +
                    "consistency=%.3f ms | classification=%.3f ms | peak heap=%.2f MB%n",
                    spec.name(), trial, consistent, initMs,
                    consistencyMs, classificationMs, peakHeapMB);

            return new TrialResult(consistent, hierarchy, "SUCCESS");

        } catch (Exception e) {
            rows.add(csv(ontologyName) + "," + spec.name() + "," + trial +
                    ",ERROR," + (consistent == null ? "" : consistent) +
                    ",," + initMs + "," + consistencyMs + "," +
                    classificationMs + "," + peakHeapMB + "," +
                    csv(e.toString()));
            System.err.println(spec.name() + " trial " + trial + " failed: " + e);
            return new TrialResult(
                    consistent != null && consistent,
                    hierarchy,
                    "ERROR");
        } finally {
            if (reasoner != null) reasoner.dispose();
        }
    }

    private static Set<String> hierarchySignature(
            OWLOntology ontology, OWLReasoner reasoner) {
        Set<String> signature = new TreeSet<>();
        for (OWLClass subClass : ontology.getClassesInSignature()) {
            for (OWLClass superClass :
                    reasoner.getSuperClasses(subClass, false).getFlattened()) {
                signature.add(subClass.getIRI() + " < " + superClass.getIRI());
            }
        }
        return signature;
    }

    private static void compareReasoners(
            Map<String, Map<String, Map<Integer, TrialResult>>> results,
            List<String> rows) {
        for (var ontologyEntry : results.entrySet()) {
            String ontology = ontologyEntry.getKey();
            Map<String, Map<Integer, TrialResult>> reasoners = ontologyEntry.getValue();
            List<String> names = new ArrayList<>(reasoners.keySet());

            for (int i = 0; i < names.size(); i++) {
                for (int j = i + 1; j < names.size(); j++) {
                    String a = names.get(i);
                    String b = names.get(j);

                    for (int trial = 1; trial <= MEASURED_RUNS; trial++) {
                        TrialResult resultA = reasoners.get(a).get(trial);
                        TrialResult resultB = reasoners.get(b).get(trial);
                        if (resultA == null || resultB == null) continue;

                        if (!"SUCCESS".equals(resultA.status()) ||
                                !"SUCCESS".equals(resultB.status())) {
                            rows.add(csv(ontology) + "," + trial + "," + a + "," +
                                    b + ",,,NOT_COMPARABLE");
                            continue;
                        }

                        boolean consistencyMatch =
                                resultA.consistent() == resultB.consistent();
                        String hierarchyMatch = "";
                        if (resultA.consistent() && resultB.consistent()) {
                            hierarchyMatch = Boolean.toString(
                                    resultA.inferredHierarchy().equals(
                                            resultB.inferredHierarchy()));
                        }

                        String status = !consistencyMatch ? "CONSISTENCY_DIFFERENCE" :
                                ("false".equals(hierarchyMatch)
                                        ? "CLASSIFICATION_DIFFERENCE" : "MATCH");
                        rows.add(csv(ontology) + "," + trial + "," + a + "," +
                                b + "," + consistencyMatch + "," +
                                hierarchyMatch + "," + status);
                    }
                }
            }
        }
    }

    private static String csv(String value) {
        if (value == null) return "";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
