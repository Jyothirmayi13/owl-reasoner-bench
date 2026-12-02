package org.owlbench.benchmark;

import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

public class BenchmarkAnalyzer {

    private static final Path INPUT =
            Path.of("analysis/results/benchmark-results-v3.csv");

    private static final Path OUTPUT =
            Path.of("analysis/results/benchmark-summary-v3.csv");

    static class Stats {
        List<Double> values = new ArrayList<>();

        void add(double value) {
            values.add(value);
        }

        double mean() {
            return values.stream()
                    .mapToDouble(Double::doubleValue)
                    .average().orElse(0);
        }

        double median() {
            List<Double> sorted = new ArrayList<>(values);
            Collections.sort(sorted);

            int n = sorted.size();

            if (n == 0) return 0;

            if (n % 2 == 0) {
                return (sorted.get(n / 2 - 1)
                        + sorted.get(n / 2)) / 2.0;
            }

            return sorted.get(n / 2);
        }

        double sd() {
            if (values.size() < 2) return 0;

            double mean = mean();

            double variance = values.stream()
                    .mapToDouble(v -> Math.pow(v - mean, 2))
                    .sum() / (values.size() - 1);

            return Math.sqrt(variance);
        }

        double min() {
            return values.stream()
                    .mapToDouble(Double::doubleValue)
                    .min().orElse(0);
        }

        double max() {
            return values.stream()
                    .mapToDouble(Double::doubleValue)
                    .max().orElse(0);
        }
    }

    static class Group {
        Stats init = new Stats();
        Stats check = new Stats();
        Stats initMemory = new Stats();
        Stats checkMemory = new Stats();

        int successful = 0;
        int failed = 0;
    }

    public static void main(String[] args) throws Exception {

        Map<String, Group> groups = new LinkedHashMap<>();

        List<String> lines = Files.readAllLines(INPUT);

        for (int i = 1; i < lines.size(); i++) {

            String[] c = lines.get(i).split(
                    ",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", -1);

            if (c.length < 13) continue;

            String ontology = c[0].replace("\"", "");
            String reasoner = c[1];
            String status = c[3];

            // Profile skips are not execution failures.
            if (status.equals("SKIPPED_PROFILE")) {
                continue;
            }

            String key = ontology + "|" + reasoner;

            Group g = groups.computeIfAbsent(
                    key, k -> new Group());

            if (!status.equals("SUCCESS")) {
                g.failed++;
                continue;
            }

            g.init.add(Double.parseDouble(c[5]));
            g.check.add(Double.parseDouble(c[6]));
            g.initMemory.add(Double.parseDouble(c[11]));
            g.checkMemory.add(Double.parseDouble(c[12]));

            g.successful++;
        }

        List<String> output = new ArrayList<>();

        output.add(
                "Ontology,Reasoner,Successful_Runs,Failed_Runs," +
                "Init_Mean,Init_Median,Init_SD,Init_Min,Init_Max," +
                "Check_Mean,Check_Median,Check_SD,Check_Min,Check_Max," +
                "Init_Heap_Delta_Mean_MB,Check_Heap_Delta_Mean_MB"
        );

        for (Map.Entry<String, Group> entry : groups.entrySet()) {

            String[] identity = entry.getKey().split("\\|", 2);

            String ontology = identity[0];
            String reasoner = identity[1];

            Group g = entry.getValue();

            output.add(
                    quote(ontology) + "," +
                    reasoner + "," +
                    g.successful + "," +
                    g.failed + "," +

                    g.init.mean() + "," +
                    g.init.median() + "," +
                    g.init.sd() + "," +
                    g.init.min() + "," +
                    g.init.max() + "," +

                    g.check.mean() + "," +
                    g.check.median() + "," +
                    g.check.sd() + "," +
                    g.check.min() + "," +
                    g.check.max() + "," +

                    g.initMemory.mean() + "," +
                    g.checkMemory.mean()
            );
        }

        Files.write(OUTPUT, output);

        System.out.println("STATISTICAL ANALYSIS COMPLETED");
        System.out.println("Groups analyzed: " + groups.size());
        System.out.println("Summary saved to: " + OUTPUT);
    }

    private static String quote(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}