//package TDM;

import java.io.IOException;

/* 	ALGORITHM: NOUVO-TKO (PLANNING FOR HUTECH CONFERENCE)
	--------------------------------------------------
	- UTILITY MAP FOR FAST UTILITY CALCULATIONS AND ALLOW PARALELLISM
	- PARALLELIZED EUCP, TWO DATABASE SCANS, TOP LEVEL SEARCH SPACE
	--------------------------------------------------
	RESULTS: (#CORES ARE AUTOMATIC SELECTED BY JVM @ -Xms31G -Xmx31G)

	FRUITHUT	PARA	 					SEQ
	            RUN     | JVM-MEM	VSMEM	
	K = 100		1.611	| 7.987G			3.814	| 1.745G	~2x
	K = 1000	1.907	| 7.987G			7.160	| 3.174G	~3x
	K = 10000	2.450	| 7.987G			10.165	| 4.761G	~4x
	K = 100000	5.659	| 8.042G			20.573	| 8.033G	~3x	
	LIQUOR		
	K = 100		1.759	| 7.968G			6.813	| 2.856G	~4x
	K = 1000	2.364	| 7.987G			9.904	| 4.126G	~4x	
	K = 10000	2.722	| 7.987G			12.572	| 4.920G	~4x
	K = 100000	4.804	| 8.092G			20.256	| 7.777G	~4x
	CHAINSTORE	
	K = 8		13.271	| 11.238G	7.293G	152.840	| 12.563G	~12x		
	K = 100		13.271	| 7.643G			149.386	| 8.165G	~11x
	SUSY		
	K = 8		N/A		| 32G+				N/A		| 32G+					
*/

public class TestNouvoTKO {

	public static void main(String [] args) throws IOException {
		String	dataset = "../datasets/fruithut_trans.txt";
		int		K = 100;
		boolean	eucp = true;
		boolean	parallel = true;
		boolean	bench = false;					// benchmarking flag
		String	output = "output"+(parallel ? "_parallel" : "")+".txt";
		
		long	totalRun = 5;					// maximum number of evaluations per benchmark
		double	avgRuntime, minRuntime;			// for statistical purposes
		double	avgMemory, minMemory;
	
		if (!bench) {							// regular run of the algorithm
			AlgoNouvoTKO algo = new AlgoNouvoTKO(eucp, parallel);
			algo.printLogo();
			algo.runAlgorithm(dataset, output, K, Integer.MAX_VALUE);		
			algo.printStats();
		}
		else {
			avgRuntime = 0L; minRuntime = Integer.MAX_VALUE;
			avgMemory = 0L; minMemory = Double.MAX_VALUE;
			System.out.println("Benchmarking algorithm...");
			for (long i = 0; i < totalRun; i++) {
				System.gc();

				AlgoNouvoTKO algo = new AlgoNouvoTKO(eucp, parallel);
				algo.benchmark = true;
				algo.runAlgorithm(dataset, null, K, Integer.MAX_VALUE);
								
				algo.printStats();
				avgRuntime += algo.algoRuntime;
				avgMemory += algo.algoMemUsage;
				if (minRuntime > algo.algoRuntime) minRuntime = algo.algoRuntime;
				if (minMemory > algo.algoMemUsage) minMemory = algo.algoMemUsage;				
			}
			avgRuntime /= totalRun;
			avgMemory /= totalRun;
			
			System.out.println("===== BENCHMARK RESULTS =====");
			System.out.println("- Avg runtime : " + avgRuntime + " ms (" + avgRuntime / 1000.0 + " s)");
			System.out.println("- Avg memory  : " + avgMemory  + " MB");
			System.out.println("- Best runtime: " + minRuntime + " ms (" + minRuntime / 1000.0 + " s)");
			System.out.println("- Best memory : " + minMemory  + " MB");
			System.out.println("=============================");
		}
	}	
}
