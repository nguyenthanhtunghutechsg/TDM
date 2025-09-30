//package TDM;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

public class Dataset {
	
	List<Transaction> transactions;						// the list of transactions in this dataset	
	ConcurrentHashMap<Integer, Double> mapTWU;			// for parallel TWU calculations
	
	private boolean useParallel = true;
	
	private int maxItem = 0;							// the largest item name
	private long maxTransLength = 0;					// longest transaction length
	private long sumTransLength = 0;					// total transactions length
	public	double sumUtility = 0.0d;
	
	// main constructor
    public Dataset(String datasetPath, int maximumTransactionCount) throws IOException {
    	useParallel = false;
		mapTWU = new ConcurrentHashMap<>();		// use concurrent map if request parallel
    	
     	// sequentially load the dataset, perform first database scan
    	loadDataset(datasetPath, maximumTransactionCount);
    }

    // constructor with optional parallelism for faster operations
    public Dataset(String datasetPath, boolean parallel, int maximumTransactionCount) throws IOException {
    	useParallel = true;
    	mapTWU = new ConcurrentHashMap<>();		// use concurrent map if request parallel
    	
    	// load the dataset, either in parallel or sequential and perform first database scan    	
    	loadDataset(datasetPath, maximumTransactionCount);
    }

    private void loadDataset(String datasetPath, int maximumTransactionCount) throws IOException {
    	
        transactions = new ArrayList<Transaction>();	// Initialize a list to store transactions in memory

        if (useParallel) {
            AtomicInteger i = new AtomicInteger(0);
            Path path = Paths.get(datasetPath);
            try (Stream<String> lines = Files.lines(path)) {
                lines.forEach(s -> {
                	if (!s.isEmpty() && 
                		s.charAt(0) != '#' &&
                		s.charAt(0) != '@' && 
                		i.get() < maximumTransactionCount) {
                		transactions.add(createTransaction(i.get(), s));	// read the transaction
                		i.incrementAndGet();
                	}
                });
            } 
            catch (IOException ex) {
            	throw ex;
            }            	
        }
        else {
	        BufferedReader br = new BufferedReader(new FileReader(datasetPath));
	        String line;
	        int i = 0;
	        while((line = br.readLine()) != null) {
				// bypass comments and empty lines
				if (line.isEmpty() == true || line.charAt(0) == '#' || line.charAt(0) == '@') continue;
				transactions.add(createTransaction(i, line));	// read the transaction
				i++;
		    	if(i == maximumTransactionCount) break;		// prevent exceeding the number of transactions	    	
	        }        	
			br.close();
        }
	}
    
    // create a transaction object from a string read from the input file
    private synchronized Transaction createTransaction(int tid, String line) {    	
    	String[] split = line.split(":");								// split the line into tokens using ":"    	
    	double transactionUtility = Double.parseDouble(split[1]);		// Get the transaction utility
        String[] itemsString = split[0].split(" ");						// Get the list of items
        String[] itemsUtilitiesString = split[2].split(" ");			// Get the list of item utilities
        int[] items = new  int[itemsString.length];						// store the items and their utilities
        double[] utilities = new double[itemsString.length];
        
        for (int i = 0; i < items.length; i++) {						// for each item        	
        	items[i] = Integer.parseInt(itemsString[i]);				// store that item        	
        	utilities[i] = Double.parseDouble(itemsUtilitiesString[i]);	// and its utility in that transaction
            if(items[i] > maxItem) maxItem = items[i];					// determine the largest item name

    		Double twu = mapTWU.get(items[i]);
    		twu = (twu == null) ? transactionUtility : twu + transactionUtility;
    		mapTWU.put(items[i], twu);
        }

        if (maxTransLength < items.length)	maxTransLength = items.length;
        
       	sumTransLength += items.length;
       	sumUtility += transactionUtility; 
       	
       	return new Transaction(tid, items, utilities, transactionUtility);	// create the transaction;;
    }

    public boolean isParallel() {
    	return useParallel;
    }
    
    // returns the list of all transactions
    public List<Transaction> getTransactions() {
        return transactions;
    }

    // returns the largest item within the database
    public int getMaxItem() {
        return maxItem;
    }

    public void setMaxItem(int newMax) {
    	this.maxItem = newMax;
    }
    
    // returns the maximum transaction length
    public long getMaxTransLength() {
    	return maxTransLength;
    }

    // returns the average transaction length
    public double getAvgTransLength() {
    	return (double) sumTransLength / transactions.size(); 
    }

    public Set<Integer> getItems() {
   		return mapTWU.keySet();
    }
    
    public int getItemCount() {
		return mapTWU.keySet().size();
    }

    public int getTransactionCount() {
    	return transactions.size();
    }
    
    public Double getTWU(Integer item) {
		return mapTWU.get(item);
    }
    
    public List<Integer> getPromisingItems(double minUtility) {
    	List<Integer> itemsToKeep = new ArrayList<>();
    	for (Integer i : mapTWU.keySet())
    		if (mapTWU.get(i) > minUtility)
    			itemsToKeep.add(i);
    	return itemsToKeep;
    }
}
