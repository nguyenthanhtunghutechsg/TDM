//package TDM;
 
// Transaction class
//
// Coded by Trinh D.D. Nguyen
// Version 1.1 - Nov, 2020
//
public class Transaction {

    int tid;
    int[] items;				// list of items contained within the transaction
    double[] utilities;			// list of utilities associated to items within the transaction
    double transactionUtility; 	// the transaction utility value (TU)

    // main constructor
    public Transaction(int tid, int[] items, double[] utilities, double transactionUtility) {
    	this.tid = tid;
    	this.items = items;
    	this.utilities = utilities;
    	this.transactionUtility = transactionUtility;
    }
        
    // returns the list of items in the transaction
    public int[] getItems() {
        return items;
    }
    
    // returns the list of utilities of items in the transaction
    public double[] getUtilities() {
        return utilities;
    }

    // returns the transaction utility value
	public double getUtility()
	{
		return transactionUtility;
	}

	// return the length of the transaction
	public long length()
	{
		return items.length;
	}
}
