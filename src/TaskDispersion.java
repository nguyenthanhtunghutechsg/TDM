//package TDM;

import java.io.IOException;
import java.util.List;

public interface TaskDispersion {
	void searchSerial(int[] prefix, UtilityMap pUL, List<UtilityMap> ULs) throws IOException;
	void searchParallel(int[] prefix, UtilityMap pUL, List<UtilityMap> ULs) throws IOException;
	void search(int[] prefix, UtilityMap pUL, List<UtilityMap> ULs) throws IOException;
}
