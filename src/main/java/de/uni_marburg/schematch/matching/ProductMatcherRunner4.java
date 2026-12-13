
package de.uni_marburg.schematch.matching;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.HashSet;

import de.uni_marburg.schematch.matchtask.columnpair.ColumnPair;
import de.uni_marburg.schematch.data.Column;

public class ProductMatcherRunner4 {

    public static void main(String[] args) throws Exception {

        String folder =
            "C:/Users/user/OneDrive/바탕 화면/product_top_100";

        int maxFiles = 10;
        int maxRows = 4000;

        // =====================================
        // 1. Dateien einlesen
        // =====================================

        ProductDataReader reader = new ProductDataReader();

        List<Column> allColumns = new ArrayList<>();

        // NEU: Herkunft jeder Spalte speichern
        List<String> columnSources = new ArrayList<>();

        List<Path> files;

        try (Stream<Path> stream = Files.list(Path.of(folder))) {

            files = stream
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".json.gz"))
                .sorted()
                .limit(maxFiles)
                .toList();
        }

        for (Path file : files) {

            System.out.println("Reading: " + file.getFileName());

            List<Column> columns =
                reader.readColumns(file.toString(), maxRows);

            for (Column column : columns) {

                allColumns.add(column);

                columnSources.add(
                    file.getFileName().toString()
                );
            }
        }

        int n = allColumns.size();

        long totalPairs = (long) n * (n - 1) / 2;

        System.out.println("\n===== Before Blocking =====");

        System.out.println("Total columns: " + n);
        System.out.println("Total pairs: " + totalPairs);

        // =====================================
        // 2. Inverted Index
        // =====================================

        ColumnPairBlocking invertedBlocking =
            new ColumnPairBlocking();

        Map<Integer, Set<Integer>> invertedCandidates =
            invertedBlocking.generateCandidates(allColumns);

        // =====================================
        // 3. Adaptive Sorted Neighborhood
        // =====================================

        ColumnPairAdaptiveSortedNeighborhoodBlocking adaptiveBlocking =
            new ColumnPairAdaptiveSortedNeighborhoodBlocking();

        Map<Integer, Set<Integer>> candidates =
            adaptiveBlocking.generateCandidates(
                allColumns,
                invertedCandidates
            );

        // =====================================
        // 4. Candidate Sets
        // =====================================

        Set<String> invertedPairs =
            convertCandidates(invertedCandidates);

        Set<String> adaptivePairs =
            convertCandidates(candidates);

        // =====================================
        // 5. Adaptive Matcher
        // =====================================

        ColumnPairAdaptiveMatcher matcher =
            new ColumnPairAdaptiveMatcher();

        double[] thresholds = {
            0.5, 0.6, 0.75, 0.8, 0.85
        };

        String[] modeName = {
            "All",
            "Ohne Label",
            "Ohne Instance",
            "Ohne Datatype"
        };

        // NEU: Einstellungen für detaillierte Ausgabe

        double detailThreshold = 0.85;

        boolean onlyLost = false;

        // =====================================
        // 6. Ablation Study
        // =====================================

        for (int mode = 0; mode < 4; mode++) {

            // Ground Truth für jeden Threshold

            List<Set<String>> groundTruths =
                new ArrayList<>();

            for (int t = 0; t < thresholds.length; t++) {

                groundTruths.add(new HashSet<>());
            }

            // =====================================
            // 7. Brute Force Ground Truth
            // =====================================

            if (mode == 0) {

                System.out.println(
                    "\n===== Detailed Matches ====="
                );

                System.out.println(
                    "Mode: " + modeName[mode]
                );

                System.out.println(
                    "Threshold: " + detailThreshold
                );
            }

            for (int i = 0; i < n; i++) {

                for (int j = i + 1; j < n; j++) {

                    ColumnPair pair = new ColumnPair(
                        allColumns.get(i),
                        allColumns.get(j)
                    );

                    double score = matcher.match(pair, mode);

                    String key = i + ":" + j;

                    // =====================================
                    // NEU: Detaillierte Ausgabe
                    // =====================================

                    if (mode == 0 && score >= detailThreshold) {

                        boolean inInverted =
                            invertedPairs.contains(key);

                        boolean inAdaptive =
                            adaptivePairs.contains(key);

                        // Alle Matches oder nur verlorene
                        // Matches von Adaptive SN ausgeben

                        if (!onlyLost || !inAdaptive) {

                            System.out.println(
                                "--------------------------------"
                            );

                            System.out.println(
                                "Pair ID: " + key
                            );

                            System.out.println(
                                "Source File: " +
                                columnSources.get(i)
                            );

                            System.out.println(
                                "Source Column: " +
                                allColumns.get(i).getLabel()
                            );

                            System.out.println(
                                "Target File: " +
                                columnSources.get(j)
                            );

                            System.out.println(
                                "Target Column: " +
                                allColumns.get(j).getLabel()
                            );

                            System.out.printf(
                                "Similarity: %.4f%n", score
                            );

                            System.out.println(
                                "Inverted Index: " +
                                (inInverted
                                    ? "Preserved (TP)"
                                    : "Lost (FN)")
                            );

                            System.out.println(
                                "Adaptive SN: " +
                                (inAdaptive
                                    ? "Preserved (TP)"
                                    : "Lost (FN)")
                            );
                        }
                    }

                    // =====================================
                    // Ground Truth speichern
                    // =====================================

                    for (int t = 0;
                         t < thresholds.length;
                         t++) {

                        if (score >= thresholds[t]) {

                            groundTruths.get(t).add(key);
                        }
                    }
                }
            }

            // =====================================
            // 8. Blocking Evaluation
            // =====================================

            for (int t = 0; t < thresholds.length; t++) {

                Set<String> groundTruth =
                    groundTruths.get(t);

                System.out.println(
                    "\n===================="
                );

                System.out.println(
                    "Mode: " + modeName[mode]
                );

                System.out.println(
                    "Threshold: " + thresholds[t]
                );

                // Inverted Index

                evaluate(
                    "Inverted Index",
                    totalPairs,
                    groundTruth,
                    invertedPairs
                );

                // Adaptive Sorted Neighborhood

                evaluate(
                    "Adaptive Sorted Neighborhood",
                    totalPairs,
                    groundTruth,
                    adaptivePairs
                );
            }
        }

        System.out.println("\n===== Finished =====");
    }

    // =====================================
    // 9. Candidate-Paare vereinheitlichen
    // =====================================

    public static Set<String> convertCandidates(

        Map<Integer, Set<Integer>> candidates

    ) {

        Set<String> result = new HashSet<>();

        for (int i : candidates.keySet()) {

            for (int j : candidates.get(i)) {

                if (i != j) {

                    int a = Math.min(i, j);
                    int b = Math.max(i, j);

                    result.add(a + ":" + b);
                }
            }
        }

        return result;
    }

    // =====================================
    // 10. Blocking Evaluation Methode
    // =====================================

    public static void evaluate(

        String blockerName,
        long totalPairs,
        Set<String> groundTruth,
        Set<String> candidates

    ) {

        int candidateCount = candidates.size();

        int groundTruthCount = groundTruth.size();

        int preserved = 0;

        // =====================================
        // Preserved Matches
        // =====================================

        for (String pair : candidates) {

            if (groundTruth.contains(pair)) {

                preserved++;
            }
        }

        int lost = groundTruthCount - preserved;

        // =====================================
        // Confusion Matrix
        // =====================================

        int tp = preserved;

        int fp = candidateCount - preserved;

        int fn = lost;

        long tn = totalPairs - tp - fp - fn;

        // =====================================
        // Reduction Ratio
        // =====================================

        double rr = totalPairs == 0

            ? Double.NaN

            : 1.0 - (double) candidateCount / totalPairs;

        // RR: Welcher Anteil aller möglichen
        // Spaltenpaare durch das Blocking
        // ausgeschlossen wird.

        // =====================================
        // Pair Completeness (Recall)
        // =====================================

        double pc = groundTruthCount == 0

            ? Double.NaN

            : (double) preserved / groundTruthCount;

        // PC: Welcher Anteil der im Ground Truth
        // enthaltenen Matches durch das Blocking
        // erhalten bleibt.

        // =====================================
        // Pair Quality (Precision)
        // =====================================

        double pq = candidateCount == 0

            ? Double.NaN

            : (double) preserved / candidateCount;

        // PQ: Welcher Anteil der vom Blocker
        // erzeugten Kandidatenpaare im
        // Ground Truth enthalten ist.

        // =====================================
        // Ergebnisse ausgeben
        // =====================================

        System.out.println("\nBlocker: " + blockerName);

        System.out.println(
            "Total pairs: " + totalPairs
        );

        System.out.println(
            "Candidates: " + candidateCount
        );

        System.out.println(
            "Removed pairs: " + (totalPairs - candidateCount)
        );

        System.out.println(
            "Ground Truth: " + groundTruthCount
        );

        System.out.println("Preserved: " + preserved);

        System.out.println("Lost: " + lost);

        System.out.println("TP: " + tp);
        System.out.println("FP: " + fp);
        System.out.println("FN: " + fn);
        System.out.println("TN: " + tn);

        System.out.println("Reduction Ratio: " + rr);

        System.out.println("Pair Completeness: " + pc);

        System.out.println("Pair Quality: " + pq);
    }
}
