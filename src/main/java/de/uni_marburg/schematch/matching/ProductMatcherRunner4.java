package de.uni_marburg.schematch.matching;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import java.util.stream.Collectors;
import java.util.stream.Stream;

import de.uni_marburg.schematch.data.Column;
import de.uni_marburg.schematch.matchtask.columnpair.ColumnPair;

public class ProductMatcherRunner4 {

    public static void main(String[] args) throws Exception {

        // 1. Einstellungen

        String folder =
            "C:/Users/user/OneDrive/바탕 화면/product_top_100";

        int maxFiles = 10;
        int maxRows = 500;

        double threshold = 0.5;


        // 2. Dateien einlesen

        ProductDataReader reader = new ProductDataReader();

        List<Path> files;

        try (Stream<Path> stream = Files.list(Paths.get(folder))) {

            files = stream
                    .filter(p -> p.toString().endsWith(".json.gz"))
                    .sorted()
                    .limit(maxFiles)
                    .collect(Collectors.toList());
        }

        List<Column> allColumns = new ArrayList<>();

        for (Path file : files) {

            List<Column> columns =
                    reader.readColumns(file.toString(), maxRows);

            allColumns.addAll(columns);

            System.out.println("Loaded: " + file.getFileName());
        }


        // 3. Anzahl aller möglichen Paare

        int n = allColumns.size();

        long totalPairs = (long) n * (n - 1) / 2;

        System.out.println("===== Before Blocking =====");

        System.out.println("Total columns: " + n);
        System.out.println("Total pairs: " + totalPairs);


        // 4. Adaptive Matcher

        ColumnPairAdaptiveMatcher matcher =
                new ColumnPairAdaptiveMatcher();


        // 5. Brute Force und Pseudo Ground Truth

        Set<String> pseudoGroundTruth = new HashSet<>();

        long bruteForceStart = System.nanoTime();

        for (int i = 0; i < allColumns.size(); i++) {

            for (int j = i + 1; j < allColumns.size(); j++) {

                ColumnPair pair = new ColumnPair(
                        allColumns.get(i),
                        allColumns.get(j)
                );

                double score = matcher.match(pair);

                if (score >= threshold) {

                    pseudoGroundTruth.add(i + ":" + j);
                }
            }
        }

        long bruteForceEnd = System.nanoTime();

        double bruteForceTime =
                (bruteForceEnd - bruteForceStart) / 1_000_000.0;


        System.out.println("===== Pseudo Ground Truth =====");

        System.out.println("Threshold: " + threshold);

        System.out.println("Matches: " + pseudoGroundTruth.size());

        System.out.printf(
                "Brute Force Time: %.2f ms%n",
                bruteForceTime
        );


        // 6. Blocking

        long blockingStart = System.nanoTime();


        // 6.1 Inverted Index

        ColumnPairBlocking invertedBlocker =
                new ColumnPairBlocking();

        Map<Integer, Set<Integer>> invertedCandidates =
                invertedBlocker.generateCandidates(allColumns);


        // 6.2 Adaptive Sorted Neighborhood

        ColumnPairAdaptiveSortedNeighborhoodBlocking adaptiveBlocker =
                new ColumnPairAdaptiveSortedNeighborhoodBlocking();

        Map<Integer, Set<Integer>> adaptiveCandidates =
                adaptiveBlocker.generateCandidates(
                        allColumns,
                        invertedCandidates
                );


        // 6.3 Doppelte Paare vermeiden

        Map<Integer, Set<Integer>> candidates = new HashMap<>();

        for (int i : adaptiveCandidates.keySet()) {

            for (int j : adaptiveCandidates.get(i)) {

                if (i == j) {
                    continue;
                }

                int a = Math.min(i, j);
                int b = Math.max(i, j);

                candidates
                    .computeIfAbsent(a, k -> new HashSet<>())
                    .add(b);
            }
        }

        long blockingEnd = System.nanoTime();

        double blockingTime =
                (blockingEnd - blockingStart) / 1_000_000.0;


        // 7. Matching nach dem Blocking

        Set<String> blockedMatches = new HashSet<>();

        long matchingStart = System.nanoTime();

        for (int i : candidates.keySet()) {

            for (int j : candidates.get(i)) {

                ColumnPair pair = new ColumnPair(
                        allColumns.get(i),
                        allColumns.get(j)
                );

                double score = matcher.match(pair);

                if (score >= threshold) {

                    blockedMatches.add(i + ":" + j);
                }
            }
        }

        long matchingEnd = System.nanoTime();

        double matchingTime =
                (matchingEnd - matchingStart) / 1_000_000.0;


        // 8. Confusion Matrix für Blocking

        long tp = 0;
        long fp = 0;
        long fn = 0;
        long tn = 0;

        for (int i = 0; i < allColumns.size(); i++) {

            for (int j = i + 1; j < allColumns.size(); j++) {

                String pair = i + ":" + j;

                boolean actual =
                        pseudoGroundTruth.contains(pair);

                boolean predicted =
                        candidates.containsKey(i)
                        && candidates.get(i).contains(j);

                if (actual && predicted) {

                    tp++;

                } else if (!actual && predicted) {

                    fp++;

                } else if (actual && !predicted) {

                    fn++;

                } else {

                    tn++;
                }
            }
        }


        // 9. Anzahl der Kandidaten und Matches

        long candidateCount = tp + fp;

        long removed = fn + tn;

        long preserved = tp;

        long lost = fn;


        // 10. Evaluation Metrics

        // Reduction Ratio

        double rr = totalPairs == 0
                ? 0.0
                : (double) removed / totalPairs;


        // Pair Completeness (Recall)

        double pc = (tp + fn) == 0
                ? 0.0
                : (double) tp / (tp + fn);


        // Pair Quality (Precision)

        double pq = (tp + fp) == 0
                ? 0.0
                : (double) tp / (tp + fp);


        // Accuracy

        double accuracy = totalPairs == 0
                ? 0.0
                : (double) (tp + tn) / totalPairs;


        // Precision und Recall

        double precision = pq;

        double recall = pc;


        // F1-Score

        double f1 = (precision + recall) == 0
                ? 0.0
                : 2 * precision * recall
                    / (precision + recall);


        // 11. Laufzeit und Speedup

        double totalTime = blockingTime + matchingTime;

        double speedup = totalTime == 0
                ? Double.NaN
                : bruteForceTime / totalTime;


        // 12. Ergebnisse

        System.out.println(
                "===== Adaptive Sorted Neighborhood ====="
        );

        System.out.println("Candidates: " + candidateCount);

        System.out.println("Removed: " + removed);

        System.out.println("Preserved Matches: " + preserved);

        System.out.println("Lost Matches: " + lost);

        System.out.println("Matcher Matches: " + blockedMatches.size());


        // Confusion Matrix

        System.out.println("TP: " + tp);
        System.out.println("FP: " + fp);
        System.out.println("FN: " + fn);
        System.out.println("TN: " + tn);


        // Evaluation Metrics

        System.out.printf("RR: %.4f%n", rr);
        System.out.printf("PC: %.4f%n", pc);
        System.out.printf("PQ: %.4f%n", pq);

        System.out.printf("Accuracy: %.4f%n", accuracy);
        System.out.printf("Precision: %.4f%n", precision);
        System.out.printf("Recall: %.4f%n", recall);
        System.out.printf("F1-Score: %.4f%n", f1);


        // Laufzeit

        System.out.printf(
                "Blocking Time: %.2f ms%n",
                blockingTime
        );

        System.out.printf(
                "Matching Time: %.2f ms%n",
                matchingTime
        );

        System.out.printf(
                "Total Time: %.2f ms%n",
                totalTime
        );

        System.out.printf(
                "Speedup: %.2fx%n",
                speedup
        );

        System.out.println("Finished");
    }
}