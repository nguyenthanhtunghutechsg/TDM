//package TDM;

import java.io.*;
import java.util.*;

/**
 * Comprehensive test to verify output consistency between parallel and non-parallel versions
 * of the TKO algorithm across multiple k values (10, 100, 1000, 10000).
 * 
 * This test runs both AlgoNouvoTKO and OptimizedAlgoNouvoTKO in parallel and sequential modes
 * and compares their outputs to ensure algorithmic correctness is maintained.
 * 
 * @author Trinh D.D. Nguyen
 */
public class TestOutputVerification {
    
    private static final int[] K_VALUES = {10, 100, 1000, 10000};
    private static final String[] DATASETS = {
        "../datasets/fruithut_trans.txt",
        "../datasets/chainstore_trans.txt",
        "../datasets/liquor_trans.txt"
    };
    
    private static final boolean EUCP_ENABLED = true;
    private static final int MAX_TRANS = Integer.MAX_VALUE;
    
    public static void main(String[] args) throws IOException {
        System.out.println("=== TKO OUTPUT VERIFICATION TEST ===");
        System.out.println("Testing k values: " + Arrays.toString(K_VALUES));
        System.out.println("Datasets: " + Arrays.toString(DATASETS));
        System.out.println("EUCP: " + (EUCP_ENABLED ? "Enabled" : "Disabled"));
        System.out.println();
        
        boolean allTestsPassed = true;
        
        for (String dataset : DATASETS) {
            System.out.println("Testing dataset: " + dataset);
            System.out.println("=".repeat(60));
            
            for (int k : K_VALUES) {
                System.out.println("Testing k = " + k);
                System.out.println("-".repeat(30));
                
                boolean testPassed = runVerificationTest(dataset, k);
                allTestsPassed &= testPassed;
                
                System.out.println("Result: " + (testPassed ? "PASSED" : "FAILED"));
                System.out.println();
            }
            System.out.println();
        }
        
        System.out.println("=== FINAL RESULTS ===");
        System.out.println("Overall test result: " + (allTestsPassed ? "ALL TESTS PASSED" : "SOME TESTS FAILED"));
        
        if (allTestsPassed) {
            System.out.println("✓ Output consistency verified between parallel and non-parallel versions");
            System.out.println("✓ Both AlgoNouvoTKO and OptimizedAlgoNouvoTKO produce identical results");
        } else {
            System.out.println("✗ Output inconsistencies detected - manual investigation required");
        }
    }
    
    /**
     * Runs verification test for a specific dataset and k value
     * @param dataset Path to the dataset file
     * @param k The k parameter value
     * @return true if all versions produce consistent output, false otherwise
     */
    private static boolean runVerificationTest(String dataset, int k) throws IOException {
        List<TestResult> results = new ArrayList<>();
        
        // Test AlgoNouvoTKO - Sequential
        System.out.print("Running AlgoNouvoTKO (Sequential)... ");
        TestResult seqResult = runAlgorithm("AlgoNouvoTKO", dataset, k, false, false);
        results.add(seqResult);
        System.out.println("Done (" + seqResult.runtime + "ms, " + seqResult.itemsetCount + " itemsets)");
        
        // Test AlgoNouvoTKO - Parallel
        System.out.print("Running AlgoNouvoTKO (Parallel)... ");
        TestResult parResult = runAlgorithm("AlgoNouvoTKO", dataset, k, false, true);
        results.add(parResult);
        System.out.println("Done (" + parResult.runtime + "ms, " + parResult.itemsetCount + " itemsets)");
        
        // Test OptimizedAlgoNouvoTKO - Sequential
        System.out.print("Running OptimizedAlgoNouvoTKO (Sequential)... ");
        TestResult optSeqResult = runAlgorithm("OptimizedAlgoNouvoTKO", dataset, k, true, false);
        results.add(optSeqResult);
        System.out.println("Done (" + optSeqResult.runtime + "ms, " + optSeqResult.itemsetCount + " itemsets)");
        
        // Test OptimizedAlgoNouvoTKO - Parallel
        System.out.print("Running OptimizedAlgoNouvoTKO (Parallel)... ");
        TestResult optParResult = runAlgorithm("OptimizedAlgoNouvoTKO", dataset, k, true, true);
        results.add(optParResult);
        System.out.println("Done (" + optParResult.runtime + "ms, " + optParResult.itemsetCount + " itemsets)");
        
        // Verify consistency
        return verifyConsistency(results);
    }
    
    /**
     * Runs a specific algorithm configuration and returns the results
     * @param algorithmName Name of the algorithm class
     * @param dataset Path to dataset
     * @param k The k parameter
     * @param isOptimized Whether to use optimized version
     * @param useParallel Whether to use parallel execution
     * @return TestResult containing execution details
     */
    private static TestResult runAlgorithm(String algorithmName, String dataset, int k, 
                                         boolean isOptimized, boolean useParallel) throws IOException {
        String outputFile = "verification_" + algorithmName + "_" + k + "_" + 
                           (useParallel ? "par" : "seq") + ".txt";
        
        long startTime = System.currentTimeMillis();
        List<Itemset> itemsets = new ArrayList<>();
        
        try {
            if (isOptimized) {
                OptimizedAlgoNouvoTKO algo = new OptimizedAlgoNouvoTKO(EUCP_ENABLED, useParallel);
                algo.benchmark = true;
                algo.runAlgorithm(dataset, outputFile, k, MAX_TRANS);
                
                // Extract itemsets from the optimized top-k manager
                itemsets = algo.topKManager.getFinalTopK();
            } else {
                AlgoNouvoTKO algo = new AlgoNouvoTKO(EUCP_ENABLED, useParallel);
                algo.benchmark = true;
                algo.runAlgorithm(dataset, outputFile, k, MAX_TRANS);
                
                // Extract itemsets from the priority queue
                while (!algo.kItemsets.isEmpty()) {
                    itemsets.add(algo.kItemsets.poll());
                }
            }
        } catch (Exception e) {
            System.err.println("Error running " + algorithmName + ": " + e.getMessage());
            e.printStackTrace();
        }
        
        long endTime = System.currentTimeMillis();
        
        // Sort itemsets by utility for consistent comparison
        Collections.sort(itemsets, new Comparator<Itemset>() {
            @Override
            public int compare(Itemset a, Itemset b) {
                // Sort by utility descending, then by itemset content for deterministic ordering
                int utilityComp = Double.compare(b.utility, a.utility);
                if (utilityComp != 0) return utilityComp;
                
                // If utilities are equal, sort by itemset string representation
                return a.toString().compareTo(b.toString());
            }
        });
        
        return new TestResult(algorithmName, useParallel, endTime - startTime, itemsets);
    }
    
    /**
     * Verifies consistency between different test results
     * @param results List of test results to compare
     * @return true if all results are consistent, false otherwise
     */
    private static boolean verifyConsistency(List<TestResult> results) {
        if (results.isEmpty()) return true;
        
        TestResult baseline = results.get(0);
        boolean consistent = true;
        
        System.out.println("Consistency Check:");
        System.out.println("Baseline: " + baseline.algorithmName + " (" + 
                          (baseline.parallel ? "Parallel" : "Sequential") + ") - " + 
                          baseline.itemsetCount + " itemsets");
        
        for (int i = 1; i < results.size(); i++) {
            TestResult current = results.get(i);
            boolean itemsetCountMatch = baseline.itemsetCount == current.itemsetCount;
            boolean utilitiesMatch = compareUtilities(baseline.itemsets, current.itemsets);
            
            System.out.println("vs " + current.algorithmName + " (" + 
                              (current.parallel ? "Parallel" : "Sequential") + ") - " + 
                              current.itemsetCount + " itemsets: " +
                              "Count=" + (itemsetCountMatch ? "✓" : "✗") + 
                              " Utilities=" + (utilitiesMatch ? "✓" : "✗"));
            
            if (!itemsetCountMatch || !utilitiesMatch) {
                consistent = false;
                System.out.println("  ⚠ Inconsistency detected!");
                
                if (!itemsetCountMatch) {
                    System.out.println("    - Different itemset counts: " + 
                                      baseline.itemsetCount + " vs " + current.itemsetCount);
                }
                
                if (!utilitiesMatch) {
                    System.out.println("    - Different utility values detected");
                    showUtilityDifferences(baseline.itemsets, current.itemsets);
                }
            }
        }
        
        // Performance comparison
        System.out.println("Performance Summary:");
        for (TestResult result : results) {
            System.out.println("  " + result.algorithmName + " (" + 
                              (result.parallel ? "Parallel" : "Sequential") + "): " + 
                              result.runtime + "ms");
        }
        
        return consistent;
    }
    
    /**
     * Compares utility values between two itemset lists
     * @param itemsets1 First itemset list
     * @param itemsets2 Second itemset list
     * @return true if utilities match within tolerance, false otherwise
     */
    private static boolean compareUtilities(List<Itemset> itemsets1, List<Itemset> itemsets2) {
        if (itemsets1.size() != itemsets2.size()) {
            return false;
        }
        
        final double TOLERANCE = 1e-6; // Small tolerance for floating point comparison
        
        for (int i = 0; i < itemsets1.size(); i++) {
            double util1 = itemsets1.get(i).utility;
            double util2 = itemsets2.get(i).utility;
            
            if (Math.abs(util1 - util2) > TOLERANCE) {
                return false;
            }
        }
        
        return true;
    }
    
    /**
     * Shows specific utility differences between two itemset lists
     * @param baseline Baseline itemset list
     * @param comparison Comparison itemset list
     */
    private static void showUtilityDifferences(List<Itemset> baseline, List<Itemset> comparison) {
        int maxShow = Math.min(5, Math.min(baseline.size(), comparison.size()));
        
        for (int i = 0; i < maxShow; i++) {
            double util1 = baseline.get(i).utility;
            double util2 = comparison.get(i).utility;
            
            if (Math.abs(util1 - util2) > 1e-6) {
                System.out.println("      Rank " + (i+1) + ": " + util1 + " vs " + util2 + 
                                  " (diff: " + Math.abs(util1 - util2) + ")");
            }
        }
    }
    
    /**
     * Helper class to store test results
     */
    private static class TestResult {
        String algorithmName;
        boolean parallel;
        long runtime;
        List<Itemset> itemsets;
        int itemsetCount;
        
        TestResult(String algorithmName, boolean parallel, long runtime, List<Itemset> itemsets) {
            this.algorithmName = algorithmName;
            this.parallel = parallel;
            this.runtime = runtime;
            this.itemsets = new ArrayList<>(itemsets);
            this.itemsetCount = itemsets.size();
        }
    }
}