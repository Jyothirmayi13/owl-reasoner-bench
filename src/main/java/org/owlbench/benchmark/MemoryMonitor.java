package org.owlbench.benchmark;

import java.lang.management.*;
import java.util.*;

public class MemoryMonitor {

    private static final List<MemoryPoolMXBean> HEAP_POOLS =
            ManagementFactory.getMemoryPoolMXBeans()
                    .stream()
                    .filter(pool ->
                            pool.getType() == MemoryType.HEAP)
                    .toList();

    public static long usedHeapBytes() {

        long total = 0;

        for (MemoryPoolMXBean pool : HEAP_POOLS) {
            MemoryUsage usage = pool.getUsage();

            if (usage != null) {
                total += usage.getUsed();
            }
        }

        return total;
    }

    public static long usedHeapMB() {
        return usedHeapBytes() / (1024 * 1024);
    }

    public static void printMemory(String label) {
        System.out.println(
                label + ": " + usedHeapMB() + " MB"
        );
    }

    public static long getHeapMaxBytes() {
        return ManagementFactory.getMemoryMXBean()
                .getHeapMemoryUsage()
                .getMax();
    }
}
