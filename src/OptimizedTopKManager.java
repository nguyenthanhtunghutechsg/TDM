//package TDM;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * OptimizedTopKManager - A high-performance replacement for
 * PriorityBlockingQueue
 * in the NouvoTKO algorithm to manage top-k itemsets with reduced thread
 * contention.
 * 
 * Key optimizations:
 * 1. Thread-local collections to eliminate synchronization during mining
 * 2. Efficient bulk merge operations
 * 3. Lock-free minUtility updates using AtomicReference
 * 4. Optimized memory usage with pre-sized collections
 * 
 * @author Trinh D.D. Nguyen (optimized version)
 */
public class OptimizedTopKManager {

    private final int k;
    private final AtomicReference<Double> globalMinUtility;
    private final ConcurrentHashMap<Thread, ThreadLocalTopK> threadLocalManagers;
    private volatile boolean mergingPhase = false;
    private final PriorityQueue<Itemset> globalQueue;
    private final Object globalLock = new Object();

    /**
     * Thread-local manager for maintaining top-k itemsets per thread
     */
    private static class ThreadLocalTopK {
        private final PriorityQueue<Itemset> topKItems;
        private final int k;
        private double localMinUtility;
        private int processedCount;
        private static final int SYNC_INTERVAL = 100;
        private static final long TIME_THRESHOLD = 50;
        long lastSyncTime;

        public ThreadLocalTopK(int k) {
            this.k = k;
            this.topKItems = new PriorityQueue<>(k + 1, (a, b) -> Double.compare(a.utility, b.utility)); // +1 to allow                                                                                                    // temporary                                                                                    // overflow
            this.localMinUtility = 0.0;
            this.processedCount = 0;
            this.lastSyncTime = System.currentTimeMillis();
        }

        public boolean shouldSync() {
           long currentTime = System.currentTimeMillis();
            return (processedCount >= SYNC_INTERVAL || 
                   currentTime - lastSyncTime >= TIME_THRESHOLD) 
                   && !topKItems.isEmpty();
        }

        public List<Itemset> getItemsForSync() {
            List<Itemset> items = new ArrayList<>(topKItems);
            topKItems.clear();
            processedCount = 0;
            lastSyncTime = System.currentTimeMillis();
            return items;
        }

        /**
         * Add an itemset to this thread's top-k collection
         * 
         * @param itemset The itemset to add
         * @return true if the itemset was added, false if rejected due to low utility
         */
        public boolean addItemset(Itemset itemset) {
            processedCount++;
            if (itemset.utility > localMinUtility) {
                topKItems.offer(itemset);
                if (topKItems.size() > k) {
                    topKItems.poll();
                    if (topKItems.size() == k) {
                        localMinUtility = topKItems.peek().utility;
                    }
                }
                return true;
            }
            return false;
        }

        public List<Itemset> getTopKItems() {
            return new ArrayList<>(topKItems);
        }


        public int size() {
            return topKItems.size();
        }
    }

    public OptimizedTopKManager(int k) {
        this.k = k;
        this.globalMinUtility = new AtomicReference<>(0.0);
        this.threadLocalManagers = new ConcurrentHashMap<>();
        this.globalQueue = new PriorityQueue<>(k, (a, b) -> Double.compare(a.utility, b.utility));
    }

    /**
     * Add an itemset to the top-k collection (thread-safe)
     * 
     * @param prefix  The itemset prefix
     * @param item    The item to add
     * @param utility The utility value
     */
    public void addItemset(int[] prefix, int item, double utility) {
        if (mergingPhase) {
            // During merging phase, reject new additions to prevent race conditions
            return;
        }

        Thread currentThread = Thread.currentThread();
        ThreadLocalTopK localManager = threadLocalManagers.computeIfAbsent(
                currentThread,
                t -> new ThreadLocalTopK(k));

        Itemset itemset = new Itemset(prefix, item, utility);
        if (localManager.addItemset(itemset)) {
            // Update global minimum utility periodically for better pruning
            //updateGlobalMinUtility(localManager.getLocalMinUtility());
            if (localManager.shouldSync()) {
                syncWithGlobal(localManager);
            }
        }
    }

    private void syncWithGlobal(ThreadLocalTopK local) {
        synchronized(globalLock) {
            List<Itemset> items = local.getItemsForSync();
            for (Itemset item : items) {
                if (item.utility > globalMinUtility.get()) {
                    globalQueue.offer(item);
                    if (globalQueue.size() > k) {
                        globalQueue.poll();
                        if (globalQueue.size() == k) {
                            double newMin = globalQueue.peek().utility;
                            globalMinUtility.set(newMin);
                            broadcastNewThreshold(newMin);
                        }
                    }
                }
            }
        }
    }
    private void broadcastNewThreshold(double newThreshold) {
        for (ThreadLocalTopK local : threadLocalManagers.values()) {
            local.localMinUtility = Math.max(local.localMinUtility, newThreshold);
        }
    }

    /**
     * Update global minimum utility using lock-free atomic operations
     */
    private void updateGlobalMinUtility(double newMinUtility) {
        globalMinUtility.updateAndGet(current -> Math.max(current, newMinUtility));
    }

    /**
     * Get current minimum utility threshold for pruning
     * 
     * @return Current minimum utility
     */
    public double getMinUtility() {
        Thread currentThread = Thread.currentThread();
        ThreadLocalTopK local = threadLocalManagers.get(currentThread);
        return local != null ? 
               Math.max(globalMinUtility.get(), local.localMinUtility) :
               globalMinUtility.get();
    }

    /**
     * Merge all thread-local collections into a final top-k result
     * 
     * @return List of top-k itemsets across all threads
     */
    public List<Itemset> getFinalTopK() {
        mergingPhase = true;

        try {
            // Collect all itemsets from all threads
            List<Itemset> allItemsets = new ArrayList<>(globalQueue);
            for (ThreadLocalTopK localManager : threadLocalManagers.values()) {
                allItemsets.addAll(localManager.getTopKItems());
            }

            // Sort by utility (descending) and keep top-k
            Collections.sort(allItemsets, (a, b) -> Double.compare(b.utility, a.utility));

            int resultSize = Math.min(k, allItemsets.size());
            return allItemsets.subList(0, resultSize);

        } finally {
            mergingPhase = false;
        }
    }

    /**
     * Get current total count of itemsets across all threads
     * 
     * @return Total number of itemsets stored
     */
    public int getTotalSize() {
        return threadLocalManagers.values().stream()
                .mapToInt(ThreadLocalTopK::size)
                .sum();
    }

    /**
     * Clear all data and reset for new run
     */
    public void clear() {
        threadLocalManagers.clear();
        globalMinUtility.set(0.0);
        mergingPhase = false;
    }

    /**
     * Get statistics about thread-local usage
     * 
     * @return Statistics string
     */
    public String getStats() {
        int threadCount = threadLocalManagers.size();
        int totalItems = getTotalSize();
        double avgItemsPerThread = threadCount > 0 ? (double) totalItems / threadCount : 0;

        return String.format("Threads: %d, Total items: %d, Avg per thread: %.2f, Min utility: %.3f",
                threadCount, totalItems, avgItemsPerThread, getMinUtility());
    }
}