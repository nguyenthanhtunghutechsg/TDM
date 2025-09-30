//package TDM;

public class Timing {
	
	public static long clock() {
		return System.currentTimeMillis();
	}
	
	public static double interval(long start, long stop) {
		return (stop - start) / 1000.0;
	}
}
