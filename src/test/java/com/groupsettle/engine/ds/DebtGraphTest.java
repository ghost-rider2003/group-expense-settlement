package com.groupsettle.engine.ds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class DebtGraphTest {

    @Test
    void detectsCyclesWithDfsAndComputesNetFlow() {
        DebtGraph graph = new DebtGraph(List.of("A", "B", "C"));
        graph.addTransfer("A", "B", 500L);
        graph.addTransfer("B", "C", 500L);
        assertFalse(graph.hasCycle());

        graph.addTransfer("C", "A", 500L);
        assertTrue(graph.hasCycle());
        assertEquals(0L, graph.netFlowPaise("A"));
        assertEquals(0L, graph.netFlowPaise("B"));
        assertEquals(0L, graph.netFlowPaise("C"));
    }

    @Test
    void bfsReachableReturnsConnectedReceivers() {
        DebtGraph graph = new DebtGraph(List.of("A", "B", "C", "D"));
        graph.addTransfer("A", "B", 1000L);
        graph.addTransfer("B", "C", 400L);

        assertEquals(List.of("A", "B", "C"), graph.bfsReachable("A"));
        assertEquals(List.of("D"), graph.bfsReachable("D"));
    }

    @Test
    void rejectsSelfTransferAndNonPositiveAmounts() {
        DebtGraph graph = new DebtGraph(List.of("A", "B"));
        assertThrows(IllegalArgumentException.class, () -> graph.addTransfer("A", "A", 100L));
        assertThrows(IllegalArgumentException.class, () -> graph.addTransfer("A", "B", 0L));
    }
}
