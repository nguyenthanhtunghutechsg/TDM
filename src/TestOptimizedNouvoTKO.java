//package TDM;

import java.io.IOException;

/**
 * Performance comparison test between original AlgoNouvoTKO and OptimizedAlgoNouvoTKO
 * 
 * This test demonstrates the performance improvements achieved by replacing 
 * PriorityBlockingQueue with OptimizedTopKManager.
 * 
 * Expected improvements:
 * - Reduced thread contention in parallel execution
 * - Better scalability with increasing number of cores
 * - Lower memory overhead due to efficient top-k management
 * - Faster execution times especially for high k values
 */
public class TestOptimizedNouvoTKO {

	public static void main(String [] args) throws IOException {
		String	dataset = "./datasets/chainstore.txt";
		int		K = 100;
		boolean	eucp = true;
		boolean	parallel = true;
		boolean	bench = true;					// benchmarking flag
		
		long	totalRun = 2;					// maximum number of evaluations per benchmark
		double	avgRuntime, minRuntime;			// for statistical purposes
		double	avgMemory, minMemory;
		
		System.out.println("=== PERFORMANCE COMPARISON TEST ===");
		System.out.println("Dataset: " + dataset);
		System.out.println("K: " + K);
		System.out.println("EUCP: " + (eucp ? "Enabled" : "Disabled"));
		System.out.println("Parallel: " + (parallel ? "Enabled" : "Disabled"));
		System.out.println("Benchmark runs: " + totalRun);
		System.out.println();
	
		if (bench) {
			// Test Original Algorithm
			System.out.println("=== TESTING ORIGINAL ALGORITHM ===");
			avgRuntime = 0;
			minRuntime = Double.MAX_VALUE;
			avgMemory = 0;
			minMemory = Double.MAX_VALUE;
			
			for (int run = 1; run <= totalRun; run++) {
				AlgoNouvoTKO algo = new AlgoNouvoTKO(eucp, parallel);
				algo.benchmark = true;
				
				System.out.print("Run " + run + ": ");
				long startTime = System.currentTimeMillis();
				algo.runAlgorithm(dataset, "output_origin.txt", K, Integer.MAX_VALUE);
				long endTime = System.currentTimeMillis();
				
				double runtime = (endTime - startTime) / 1000.0;
				double memory = algo.algoMemUsage;
				
				System.out.printf("%.3fs, %.3fMB, %d HUIs, %d candidates\n", 
						runtime, memory, algo.huiCount, algo.candidateCount.sumThenReset());
				
				avgRuntime += runtime;
				avgMemory += memory;
				minRuntime = Math.min(minRuntime, runtime);
				minMemory = Math.min(minMemory, memory);
			}
			
			avgRuntime /= totalRun;
			avgMemory /= totalRun;
			
			System.out.printf("Original - Avg: %.3fs, %.3fMB | Min: %.3fs, %.3fMB\n\n", 
					avgRuntime, avgMemory, minRuntime, minMemory);
			
			// Test Optimized Algorithm
			System.out.println("=== TESTING OPTIMIZED ALGORITHM ===");
			double optimizedAvgRuntime = 0;
			double optimizedMinRuntime = Double.MAX_VALUE;
			double optimizedAvgMemory = 0;
			double optimizedMinMemory = Double.MAX_VALUE;
			
			for (int run = 1; run <= totalRun; run++) {
				OptimizedAlgoNouvoTKO algo = new OptimizedAlgoNouvoTKO(eucp, parallel);
				algo.benchmark = true;
				
				System.out.print("Run " + run + ": ");
				long startTime = System.currentTimeMillis();
				algo.runAlgorithm(dataset, "output_origin_parallel.txt", K, Integer.MAX_VALUE);
				long endTime = System.currentTimeMillis();
				
				double runtime = (endTime - startTime) / 1000.0;
				double memory = algo.algoMemUsage;
				
				System.out.printf("%.3fs, %.3fMB, %d HUIs, %d candidates\n", 
						runtime, memory, algo.huiCount, algo.candidateCount.sumThenReset());
				
				optimizedAvgRuntime += runtime;
				optimizedAvgMemory += memory;
				optimizedMinRuntime = Math.min(optimizedMinRuntime, runtime);
				optimizedMinMemory = Math.min(optimizedMinMemory, memory);
			}
			
			optimizedAvgRuntime /= totalRun;
			optimizedAvgMemory /= totalRun;
			
			System.out.printf("Optimized - Avg: %.3fs, %.3fMB | Min: %.3fs, %.3fMB\n\n", 
					optimizedAvgRuntime, optimizedAvgMemory, optimizedMinRuntime, optimizedMinMemory);
			
			// Performance Comparison
			System.out.println("=== PERFORMANCE IMPROVEMENT ===");
			double runtimeImprovement = ((avgRuntime - optimizedAvgRuntime) / avgRuntime) * 100;
			double memoryImprovement = ((avgMemory - optimizedAvgMemory) / avgMemory) * 100;
			double minRuntimeImprovement = ((minRuntime - optimizedMinRuntime) / minRuntime) * 100;
			double minMemoryImprovement = ((minMemory - optimizedMinMemory) / minMemory) * 100;
			
			System.out.printf("Average Runtime Improvement: %.2f%%\n", runtimeImprovement);
			System.out.printf("Average Memory Improvement: %.2f%%\n", memoryImprovement);
			System.out.printf("Best Runtime Improvement: %.2f%%\n", minRuntimeImprovement);
			System.out.printf("Best Memory Improvement: %.2f%%\n", minMemoryImprovement);
			System.out.printf("Speedup Factor: %.2fx\n", avgRuntime / optimizedAvgRuntime);
			
		} else {
			// Single run for demonstration
			System.out.println("=== SINGLE RUN DEMONSTRATION ===");
			
			// Original algorithm
			System.out.println("Running original algorithm...");
			AlgoNouvoTKO originalAlgo = new AlgoNouvoTKO(eucp, parallel);
			originalAlgo.printLogo();
			originalAlgo.runAlgorithm(dataset, "original_output.txt", K, Integer.MAX_VALUE);		
			originalAlgo.printStats();
			
			System.out.println("\n" + "=".repeat(50) + "\n");
			
			// Optimized algorithm
			System.out.println("Running optimized algorithm...");
			OptimizedAlgoNouvoTKO optimizedAlgo = new OptimizedAlgoNouvoTKO(eucp, parallel);
			optimizedAlgo.printLogo();
			optimizedAlgo.runAlgorithm(dataset, "optimized_output.txt", K, Integer.MAX_VALUE);		
			optimizedAlgo.printStats();
		}
	}
	
	/**
	 * Test different K values to demonstrate scalability improvements
	 */
	public static void testScalability(String dataset) throws IOException {
		int[] kValues = {10, 100, 1000, 10000};
		boolean eucp = true;
		boolean parallel = true;
		
		System.out.println("=== SCALABILITY TEST ===");
		System.out.println("Testing different K values to show performance scaling\n");
		
		for (int k : kValues) {
			System.out.println("Testing K = " + k);
			
			// Test original
			AlgoNouvoTKO original = new AlgoNouvoTKO(eucp, parallel);
			original.benchmark = true;
			long start = System.currentTimeMillis();
			original.runAlgorithm(dataset, null, k, Integer.MAX_VALUE);
			long originalTime = System.currentTimeMillis() - start;
			
			// Test optimized
			OptimizedAlgoNouvoTKO optimized = new OptimizedAlgoNouvoTKO(eucp, parallel);
			optimized.benchmark = true;
			start = System.currentTimeMillis();
			optimized.runAlgorithm(dataset, null, k, Integer.MAX_VALUE);
			long optimizedTime = System.currentTimeMillis() - start;
			
			double improvement = ((double)(originalTime - optimizedTime) / originalTime) * 100;
			double speedup = (double)originalTime / optimizedTime;
			
			System.out.printf("  Original: %dms, Optimized: %dms, Improvement: %.2f%%, Speedup: %.2fx\n", 
			originalTime, optimizedTime, improvement, speedup);
		}
	}
}