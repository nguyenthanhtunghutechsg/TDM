//package TDM;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

/*
                           	  ________ ______ 
  	  ___  ___  __ ___  _____/_  __/ //_/ __ \
 	 / _ \/ _ \/ // / |/ / _ \/ / / ,< / /_/ /
	/_//_/\___/\_,_/|___/\___/_/ /_/|_|\____/ 
    OptimizedNouvoTKO v0.3 - Performance Optimized
	Code by Trinh D.D. Nguyen (optimized version)
	TKO + EUCP + Tasks Dispersion Model + Optimized Top-K Management
	
	Key optimizations:
	- Replaced PriorityBlockingQueue with OptimizedTopKManager
	- Eliminated synchronization bottlenecks in parallel execution
	- Improved memory usage and reduced thread contention
	- Maintained algorithm correctness while improving performance
	
	History:	Mar, 2024	- Initial development with Static Task Dispersion Model
				Apr, 2024	- Parallelized dataset loading and TWU calculations
							  Dynamic Task Dispersion Model added
				Sep, 2025	- Performance optimization with thread-local top-k management
*/
public class OptimizedAlgoNouvoTKO implements TaskDispersion {

				long	timerStart = 0;				// for measuring running time
				long	timerStop = 0; 	
				int		k = 0;						// the k parameter
				int		huiCount = 0;				// number of discovered HUIs
	volatile	double	minUtility = 0; 			// the internal min utility variable
				boolean	enableEUCP = true;			// EUCP enabling flag
				boolean	useParallel = true;			// Parallelization flag
				boolean dynamicSplitting = false;	// dynamic task splitting flag
				LongAdder candidateCount;		// number of candidates

				// OPTIMIZED: Replaced PriorityBlockingQueue with OptimizedTopKManager
				OptimizedTopKManager topKManager;
				
				// the dataset
				Dataset dataset;
				
				// the EUCP strategy
				EUCP	pruner;

	public 		boolean	benchmark = false;	// for benchmarking purpose
	public 		double	algoRuntime = 0;	// runtime
	public 		double	algoMemUsage = 0;	// memory usage
	public 		boolean	debugging = false;	// debugging flag
	public		int		totalCores = 0;		// total processor cores
	public		int		maxCoresUsed = 0;	// maximum cores used
	public 		int		promisingSize = 0;	// size of the initial promising set	
	final		double	splitFactor = 0.2d;	// task splitting ratio
	
	class Pair {
		int		item = 0;		// an item		
		double	utility = 0;	// the utility of the item
	}
	
	public OptimizedAlgoNouvoTKO() {
		this.enableEUCP = true;
		this.useParallel = true;	
	}

	public OptimizedAlgoNouvoTKO(boolean useEUCP, boolean useParallel) {
		this.enableEUCP = useEUCP;
		this.useParallel = useParallel;
	}

	public void runAlgorithm(String input, String output, int k, int maxTrans) throws IOException {
		this.minUtility = 1;
		this.k = k;
		// OPTIMIZED: Use OptimizedTopKManager instead of PriorityBlockingQueue
		this.topKManager = new OptimizedTopKManager(k);
		this.candidateCount = new LongAdder();
		this.totalCores = Runtime.getRuntime().availableProcessors();
		
		if (this.enableEUCP)
			pruner = new EUCP();

		long timerStart = Timing.clock();		// mark the start of algorithm's time
		if (!benchmark) System.out.print("- [Para=" + useParallel + "] 1st dataset scan ["+ input + "]...");

		long loadStart = Timing.clock();		// mark the start of loading time
		dataset = new Dataset(input, useParallel, maxTrans);
		if (!benchmark) System.out.println("Done.");
				
		if (debugging) {
			System.out.println("T-AVG. . .: " + dataset.getAvgTransLength());
			System.out.println("T-MAX. . .: " + dataset.getMaxTransLength());
			System.out.println("|D|. . . .: " + dataset.getTransactionCount());
			System.out.println("#UTIL. . .: " + dataset.sumUtility);
			System.out.println("#Items . .: " + dataset.getItems().size());
			System.out.println("#Promising: " + dataset.getPromisingItems(minUtility).size());
		}

		// UL of items whose TWU >= minUtil, a.k.a promising items
		List<UtilityMap> itemsToKeep = new ArrayList<UtilityMap>();
		ConcurrentHashMap<Integer, UtilityMap>	mapItemToUL = new ConcurrentHashMap<Integer, UtilityMap>(); //  Map item to UL
		
		if (!benchmark) System.out.print("- [Para=" + useParallel + "] 2nd dataset scan ["+ input + "]...");
		scanDatasetSecondTime(itemsToKeep, mapItemToUL);
		if (!benchmark) System.out.println("Done.");
		
		long loadStop = Timing.clock();			// mark the end of loading time	
		if (!benchmark) System.out.println("- [Para=" + useParallel + "] ==> Dataset scan completed in: " + Timing.interval(loadStart, loadStop) + "s");
		
		if (!benchmark) System.out.print("- [Para=" + useParallel + "] Mining...");
		
		promisingSize = itemsToKeep.size();
		
		long miningStart = System.currentTimeMillis();		// mark the start of mining time
		search(new int[0], null, itemsToKeep);				// mine the database recursively
		long miningStop = System.currentTimeMillis();		// mark the end of mining time
		if (!benchmark) System.out.println("Done.");
		if (!benchmark) System.out.println("- [Para=" + useParallel + "] ==> Mining completed in: " + (miningStop - miningStart)/1000.0 + "s");
		
		// OPTIMIZED: Get final top-k results with efficient merging
		List<Itemset> finalResults = topKManager.getFinalTopK();
		huiCount = finalResults.size();

		// update statistics
		timerStop = Timing.clock();				// mark the end of algorithm's time
		algoRuntime = Timing.interval(timerStart, timerStop);
		algoMemUsage = peakHeapUsage();
		
		if (!benchmark) System.out.println("- [Para=" + useParallel + "] Finished.");
		if (debugging) {
			System.out.println("TopK Manager Stats: " + topKManager.getStats());
		}
		
		if (output != null)
			writeResultTofile(output, finalResults);
	}

	// construct a revised transaction, utility list and EUCS
	// OPTIMIZED: Removed synchronization as thread-local collections eliminate the need
	private void createRevisedTransaction(Transaction t, ConcurrentHashMap<Integer, UtilityMap> mapItemToUL) {
		double ru = 0;
		double newTU = 0;

		// Create a list to store items
		List<Pair> revisedTransaction = new ArrayList<Pair>();
		for (int i = 0; i < t.items.length; i++) {
			Pair pair = new Pair();
			pair.item = t.items[i];
			pair.utility = t.utilities[i];
			if(dataset.mapTWU.get(pair.item) >= minUtility) {	// added from FHM
				revisedTransaction.add(pair);
				ru += pair.utility;
				newTU += pair.utility;
			}
		}

		Collections.sort(revisedTransaction, 
				new Comparator<Pair>() {
					public int compare(Pair o1, Pair o2) { 
						return compareItems(o1.item, o2.item); 
					}
				});
		
		// construct utility list and EUCS (if needed)
		int rtranlen = revisedTransaction.size();
		for(int i = 0; i < rtranlen; i++) {
			Pair pair = revisedTransaction.get(i);

			ru = ru - pair.utility;									// subtract the utility of this item from the remaining utility				
			UtilityMap itemUL = mapItemToUL.get(pair.item);		// get the utility list of this item
			Element element = new Element(t.tid, pair.utility, ru);	// construct an UL element
			itemUL.addElement(element);								// add it to the list

			// ==== EUCP ====
			if (this.enableEUCP) {
				ConcurrentHashMap<Integer, Double> itemEUCS = pruner.getRow(pair.item);
				if(itemEUCS == null) {
					itemEUCS = new ConcurrentHashMap<Integer, Double>();
					pruner.putRow(pair.item, itemEUCS);
				}
				
				for(int j = i + 1; j < rtranlen; j++) {
					Pair pairAfter = revisedTransaction.get(j);
					Double twuSum = itemEUCS.get(pairAfter.item);
					itemEUCS.put(pairAfter.item, newTU + ((twuSum != null) ? twuSum : 0));
				}
			}
			// ==============		
		}	
	}
	
	private void scanDatasetSecondTime(
			List<UtilityMap> itemsToKeep, 
			ConcurrentHashMap<Integer, UtilityMap> mapItemToUL) {
		
		List<Integer> promising = dataset.getPromisingItems(minUtility);
		for (Integer item : promising) {
			UtilityMap uList = new UtilityMap(item);
			itemsToKeep.add(uList);				// add the item to the list of high TWU items
			mapItemToUL.put(item, uList);		// create an empty Utility List that we will fill later.
		}
		
		// sort the promising items in the ascending order of TWUs
		Collections.sort(itemsToKeep, new Comparator<UtilityMap>() {
			public int compare(UtilityMap o1, UtilityMap o2) {
				int compare = (int) (dataset.getTWU(o1.item) - dataset.getTWU(o2.item));
				if (compare == 0) { return o1.item - o2.item; }
				return compare;
			}
		});

		// second dataset scan to construct utility lists
		// if (false) {
		// 	dataset.transactions
		// 		.parallelStream()
		// 		.forEach(t -> {
		// 			createRevisedTransaction(t, mapItemToUL);
		// 		});	
		// }
		// else {
			long transCount = dataset.getTransactionCount();
			for (int tid = 0; tid < transCount; tid++) {
				createRevisedTransaction(dataset.getTransactions().get(tid), mapItemToUL);
			}
		//}
	}
	
	// ---------------------------------------------
	// SEQUENTIAL DFS-based search space exploration
	// DO NOT CALL THIS METHOD DIRECTLY
	public void searchSerial(int[] prefix, UtilityMap pUL, List<UtilityMap> ULs) throws IOException {		
		// OPTIMIZED: Get current minimum utility for better pruning
		double currentMinUtility = Math.max(minUtility, topKManager.getMinUtility());
		
		for (int i = 0; i < ULs.size(); i++) {	// for each extension X of prefix P
			UtilityMap X = ULs.get(i);
			// if X is a high utility itemset, output it
			if (X.sumIutils >= currentMinUtility)
				output(prefix, X.item, X.sumIutils);

			// if X is promising, we explore extensions of X.
			if (X.sumRutils + X.sumIutils >= currentMinUtility) {
				List<UtilityMap> exULs = new ArrayList<>();	// list of ULs of extension of X 
				for (int j = i + 1; j < ULs.size(); j++) {		// for each extension p after X
					UtilityMap Y = ULs.get(j);
					if (compareItems(X.item, Y.item) < 0) {

						// ==== EUCP ====
						if (this.enableEUCP)
							if (pruner.prunable(X.item, Y.item, currentMinUtility)) continue;
						// ==============
						candidateCount.increment();
							
						exULs.add(construct(pUL, X, Y));			// create UL for the extension pXY, add it to the list
					}
				}

				int[] newPrefix = appendItem(prefix, X.item);	// create new prefix by appending X				
				searchSerial(newPrefix, X, exULs);
			}
		}
	}

	// -------------------------------------------
	// PARALLEL DFS-based search space exploration
	// DO NOT CALL THIS METHOD DIRECTLY
	public void searchParallel(int[] prefix, UtilityMap pUL, List<UtilityMap> ULs) throws IOException {		

		ULs
		.parallelStream()
		.forEach(X -> {
			// OPTIMIZED: Get current minimum utility for better pruning
			double currentMinUtility = Math.max(minUtility, topKManager.getMinUtility());
			
			// if X is a high utility itemset, output it
			if (X.sumIutils >= currentMinUtility)
				output(prefix, X.item, X.sumIutils);

			// if X is promising, we explore extensions of X.
			if (X.sumRutils + X.sumIutils >= currentMinUtility) {
				List<UtilityMap> exULs = new ArrayList<>();	// list of ULs of extension of X 
				for (UtilityMap Y : ULs) {
					if (compareItems(X.item, Y.item) < 0) {

						// ==== EUCP ====
						if (this.enableEUCP)
							if (pruner.prunable(X.item, Y.item, currentMinUtility)) continue;
						// ==============
						
						if(X.sumRutils + X.sumIutils >= currentMinUtility&& Y.sumRutils + Y.sumIutils >= currentMinUtility){
							candidateCount.increment();
							UtilityMap newList = construct(pUL, X, Y);
							exULs.add(newList);	
						}
							// create UL for the extension pXY, add it to the list
					}
				}
				int[] newPrefix = appendItem(prefix, X.item);	// create new prefix by appending X				
				try {
					searchParallel(newPrefix, X, exULs);		// DFS deeper to extend it
				} catch (IOException e) {
					e.printStackTrace();
				}
			}
		});
	}

	// -------------------------------------------
	// DFS-BASED SEARCH SPACE EXPLORATION
	// Parameters: 
	//	- prefix: the current prefix. Initially, it is empty
	//	- pUL	: utility list of the prefix. Initially, it is empty
	//	- ULs	: utility lists corresponding to each extension of the prefix	
	public void search(int[] prefix, UtilityMap pUL, List<UtilityMap> ULs) throws IOException {
		
		if (useParallel) {
			updateUtilization();
			
			// if use dynamic task dispersion
			if (dynamicSplitting) {
				
				// compute the ratio between the extension set's size and the original promising set
				float ratio = (float) ULs.size()/promisingSize;
				
				// if this ratio is higher of equal to a predefined splitting factor, 
				// then split the task into parallel threads
				if (ratio >= splitFactor)  
					searchParallel(prefix, pUL, ULs);	// parallel search space exploration
				else
					searchSerial(prefix, pUL, ULs);		// otherwise, perform sequential exploration
				
			}
			else
				// static task dispersion model
				searchParallel(prefix, pUL, ULs);
		}
		else
			// sequential search space exploration
			searchSerial(prefix, pUL, ULs);
	}
	
	// Update processor cores usage statisctics, should be disabled when benchmarking
	private synchronized void updateUtilization() {
		int threads = Thread.activeCount();
		if (maxCoresUsed < threads)
			maxCoresUsed = threads;
	}
	
	private int[] appendItem(int[] itemset, int item) {
		int [] newgen = new int[itemset.length+1];
		System.arraycopy(itemset, 0, newgen, 0, itemset.length);
		newgen[itemset.length] = item;
		return newgen;
	}
	
	// OPTIMIZED: Removed synchronization, now uses thread-local collections
	private void output(int[] prefix, int item, double utility) {
		topKManager.addItemset(prefix, item, utility);
		// Note: minUtility is now managed internally by OptimizedTopKManager
	}

	private UtilityMap construct(UtilityMap P, UtilityMap px, UtilityMap py) {		
		UtilityMap pxyUL = new UtilityMap(py.item);	// create an empy utility list for pXY
		for(Element ex : px.mapElements.values()) {
			Element ey = findElementWithTID(py, ex.tid);
			if(ey == null) continue;
			if(P == null) {
				Element eXY = new Element(ex.tid, ex.iutils + ey.iutils, ey.rutils);
				pxyUL.addElement(eXY);		
			}
			else {
				Element e = findElementWithTID(P, ex.tid);
				if(e != null){
					Element eXY = new Element(ex.tid, ex.iutils + ey.iutils - e.iutils, ey.rutils);
					pxyUL.addElement(eXY);
				}
			}	
		}
		return pxyUL;
	}
	
	private Element findElementWithTID(UtilityMap ulist, int tid) {
		Element e = ulist.mapElements.get(tid);
		if (e != null) return e;
		return null; // not found
	}

	// OPTIMIZED: Modified to work with List<Itemset> instead of PriorityBlockingQueue
	public void writeResultTofile(String path, List<Itemset> results) throws IOException {
		BufferedWriter writer = new BufferedWriter(new FileWriter(path));
		Iterator<Itemset> iter = results.iterator();
		while (iter.hasNext()) {
			StringBuffer buffer = new StringBuffer();
			Itemset itemset = (Itemset) iter.next();
			
			// append the prefix
			for (int i = 0; i < itemset.getItemset().length; i++) {
				buffer.append(itemset.getItemset()[i]);
				buffer.append(' ');
			}
			buffer.append(itemset.item);
			
			buffer.append(" #UTIL: ");
			buffer.append(itemset.utility);
			
			writer.write(buffer.toString());
			if(iter.hasNext()) writer.newLine();
		}
		writer.close();
	}
	
	// OPTIMIZED: Backward compatibility method
	public void writeResultTofile(String path) throws IOException {
		List<Itemset> results = topKManager.getFinalTopK();
		writeResultTofile(path, results);
	}

	private int compareItems(int item1, int item2) {
		int compare = (int) (dataset.getTWU(item1) - dataset.getTWU(item2));
		return (compare == 0) ? item1 - item2 : compare;
	}

    private double peakHeapUsage() {
    	double retVal = 0;
    	try {
            List<MemoryPoolMXBean> pools = ManagementFactory.getMemoryPoolMXBeans();
			double total = 0;
			for (MemoryPoolMXBean memoryPoolMXBean : pools)
				if (memoryPoolMXBean.getType() == MemoryType.HEAP)
					total = total + memoryPoolMXBean.getPeakUsage().getUsed();
			retVal = total;
		} catch (Throwable t) {
			System.err.println("Exception: " + t);
		}
    	return retVal/1024/1024;
    }		

    public void printLogo() {
    	System.out.println(
    			  "                           ________ ______     \n"
    			+ "   ___  ___  __ ___  _____/_  __/ //_/ __ \\   \n"
    			+ "  / _ \\/ _ \\/ // / |/ / _ \\/ / / ,< / /_/ / \n"
    			+ " /_//_/\\___/\\_,_/|___/\\___/_/ /_/|_|\\____/ \n"
    			+ "                           OPTIMIZED v0.3\n");
    }
    
    public void printStats() {
		System.out.printf("========= OPTIMIZED NOUVO-TKO - v.0.3 =========\n");
		System.out.printf(" EUCP [%c] PARALLEL [%c] CORES [%2d/%2d (%3.0f%%)]\n", 
							this.enableEUCP ? 'x' : ' ', 
							this.useParallel ? 'x' : ' ',
							this.useParallel ? this.maxCoresUsed : 1, 
							this.totalCores, 
							this.maxCoresUsed*100.0f/this.totalCores);
		System.out.printf(" K. . . . . : %d\n", this.k);
		System.out.printf(" HUIs . . . : %d\n", huiCount);
		System.out.printf(" Candidates : %d\n", this.candidateCount.sum());
		System.out.printf(" Total time : ~%.3f s\n", this.algoRuntime);
		System.out.printf(" Peak memory: ~%.3f MB (%.3f GB)\n", this.algoMemUsage, this.algoMemUsage/1024);
		System.out.printf(" TopK Stats : %s\n", topKManager.getStats());
		System.out.printf("===============================================\n");
	}
}