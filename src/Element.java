//package TDM;

// Element class 
//
// Coded by Trinh D.D. Nguyen
// Version 1.0 - Mar, 2023
//
public class Element {
	public int tid;			// transaction ID   
	public double iutils;	// itemset utility   
	public double rutils;	// itemset remaining utility 
	
	public Element(int tid, double iutils, double rutils){
		this.tid = tid;
		this.iutils = iutils;
		this.rutils = rutils;
	}
}
