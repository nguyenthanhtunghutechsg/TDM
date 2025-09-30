//package TDM;

// Itemset class 
//
// Coded by Trinh D.D. Nguyen
// Version 1.0 - Mar, 2023
//
public class Itemset implements Comparable<Itemset>{

	int[]	itemset; 
	int		item;
	double	utility;
	
	public int[] getItemset() {
		return itemset;
	}

	public int getItem() {
		return item;
	}
	
	public Itemset(int[] itemset, int item, double utility){
		this.itemset = itemset;
		this.item = item;
		this.utility = utility;
	}

	public int compareTo(Itemset o) {
		if(o == this) return 0;
		long compare =  (int) (this.utility - o.utility);
		if(compare > 0) return 1;
		if(compare < 0) return -1;
		return 0;
	}

	public String toString() {
		StringBuffer temp = new StringBuffer();
		for(int item : itemset) 
			temp.append(item + ",");
		temp.append(item);
		return temp.toString();
	}
}
