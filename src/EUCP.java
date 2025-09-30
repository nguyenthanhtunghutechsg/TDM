//package TDM;

import java.util.concurrent.ConcurrentHashMap;

// Class representing the EUCP strategy
// NOTICE: This class is thread-safe
public class EUCP {
	
	ConcurrentHashMap<Integer, ConcurrentHashMap<Integer, Double>> eucs;
	
	EUCP() {
		eucs = new ConcurrentHashMap<>();
	}

	public void putRow(int item, ConcurrentHashMap<Integer, Double> row) {
		eucs.put(item, row);
	}
	
	public ConcurrentHashMap<Integer, Double> getRow(int item) {
		return eucs.get(item);
	}
	
	public void updateValue(int x, int y, double twu) {
		ConcurrentHashMap<Integer, Double> itemEUCS = eucs.get(x);
		if(itemEUCS == null) {
			itemEUCS = new ConcurrentHashMap<Integer, Double>();
			eucs.put(x, itemEUCS);
		}
		itemEUCS.put(y, twu);
	}
	
	public boolean prunable(int x, int y, double minUtil) {
		ConcurrentHashMap<Integer, Double> row = eucs.get(x);
		if(row != null) {
			Double twu = row.get(y);
			if(twu == null || twu < minUtil)
				return true;
		}		
		return false;
	}
}
