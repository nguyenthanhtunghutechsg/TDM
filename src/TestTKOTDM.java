//package TDM;

import java.io.IOException;

/* 	ALGORITHM: NOUVO-TKO
	--------------------------------------------------
	- UTILITY MAP FOR FAST UTILITY CALCULATIONS AND ALLOW PARALELLISM
	- PARALLELIZED EUCP, TWO DATABASE SCANS, TASK DISPERSION MODEL
	--------------------------------------------------
	RESULTS: (#CORES ARE AUTOMATIC SELECTED BY JVM @ -XX:+UseNUMA -Xmx128G -Xms128G)
*/

public class TestTKOTDM {

	public static void main(String [] args) throws IOException {
		String	dataset = "chainstore.txt";
		boolean	eucp = true;
		int		K = 100;
		boolean	parallel = false;
		boolean	bench = true;					// benchmarking flag
		String	output = "output"+(parallel ? "_parallel" : "")+".txt";
		double	minUtil = 3.0E+5;
		
		long	totalRun = 1;					// maximum number of evaluations per benchmark
		double	avgRuntime, minRuntime;			// for statistical purposes
		double	avgMemory, minMemory;
	
		if (!bench) {							// regular run of the algorithm
//			AlgoNouvoTKO algo = new AlgoNouvoTKO(eucp, parallel);			
//			algo.runAlgorithm(dataset, output, K, Integer.MAX_VALUE);		
//			algo.printStats();

			AlgoNouvoFHM algo = new AlgoNouvoFHM(eucp, parallel);			
			algo.runAlgorithm(dataset, output, minUtil);		
			algo.printStats();
		}
		else {
			avgRuntime = 0L; minRuntime = Integer.MAX_VALUE;
			avgMemory = 0L; minMemory = Double.MAX_VALUE;
			System.out.println("Benchmarking algorithm...");
			for (long i = 0; i < totalRun; i++) {
				System.gc();

//				AlgoNouvoTKO algo = new AlgoNouvoTKO(eucp, parallel);
//				algo.benchmark = true;
//				algo.runAlgorithm(dataset, null, K, Integer.MAX_VALUE);
//				algo.printStats();

				AlgoNouvoFHM algo = new AlgoNouvoFHM(eucp, parallel);			
				algo.benchmark = true;
				algo.runAlgorithm(dataset, null, minUtil);					
				algo.printStats();
				
				avgRuntime += algo.algoRuntime;
				avgMemory += algo.algoMemUsage;
				if (minRuntime > algo.algoRuntime) minRuntime = algo.algoRuntime;
				if (minMemory > algo.algoMemUsage) minMemory = algo.algoMemUsage;				
			}
			avgRuntime /= totalRun;
			avgMemory /= totalRun;
			
			System.out.println("===== BENCHMARK RESULTS =====");
			System.out.println("- Avg runtime : " + avgRuntime + " s");
			System.out.println("- Avg memory  : " + avgMemory  + " MB");
			System.out.println("- Best runtime: " + minRuntime + " s");
			System.out.println("- Best memory : " + minMemory  + " MB");
			System.out.println("=============================");
		}
	}	
}
