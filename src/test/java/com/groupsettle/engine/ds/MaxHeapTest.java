package com.groupsettle.engine.ds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Comparator;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class MaxHeapTest {

    @Test
    void extractsElementsInDescendingOrder() {
        MaxHeap<Integer> heap = new MaxHeap<Integer>(Comparator.naturalOrder());
        heap.insert(150);
        heap.insert(4500);
        heap.insert(300);
        heap.insert(2300);
        heap.insert(1900);

        assertEquals(5, heap.size());
        assertEquals(4500, heap.peek());
        assertEquals(4500, heap.extractMax());
        assertEquals(2300, heap.extractMax());
        assertEquals(1900, heap.extractMax());
        assertEquals(300, heap.extractMax());
        assertEquals(150, heap.extractMax());
        assertTrue(heap.isEmpty());
    }

    @Test
    void breaksTiesDeterministicallyWithCustomComparator() {
        record Node(String id, long amount) {}
        Comparator<Node> cmp = (a, b) -> {
            int c = Long.compare(a.amount(), b.amount());
            return c != 0 ? c : b.id().compareTo(a.id());
        };

        MaxHeap<Node> heap = new MaxHeap<>(cmp);
        heap.insert(new Node("m3", 1000L));
        heap.insert(new Node("m1", 1000L));
        heap.insert(new Node("m2", 1000L));

        assertEquals("m1", heap.extractMax().id());
        assertEquals("m2", heap.extractMax().id());
        assertEquals("m3", heap.extractMax().id());
    }

    @Test
    void throwsWhenExtractingFromEmptyHeap() {
        MaxHeap<Integer> heap = new MaxHeap<Integer>(Comparator.naturalOrder());
        assertThrows(NoSuchElementException.class, heap::extractMax);
        assertThrows(NoSuchElementException.class, heap::peek);
    }
}
