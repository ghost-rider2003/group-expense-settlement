package com.groupsettle.engine.ds;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Generic binary Max-Heap (Priority Queue) supporting custom deterministic ordering.
 * Implements MCAL11 Advanced Data Structures concepts: reheapUp and reheapDown.
 *
 * @param <T> element type stored in the heap
 */
public class MaxHeap<T> {

    private final List<T> heap;
    private final Comparator<T> comparator;

    public MaxHeap(Comparator<T> comparator) {
        this.comparator = Objects.requireNonNull(comparator, "comparator must not be null");
        this.heap = new ArrayList<>();
    }

    /**
     * Inserts a new element and restores the max-heap invariant via reheapUp.
     * Time complexity: O(log n).
     */
    public void insert(T item) {
        Objects.requireNonNull(item, "heap item must not be null");
        heap.add(item);
        reheapUp(heap.size() - 1);
    }

    /**
     * Removes and returns the maximum element, restoring the heap via reheapDown.
     * Time complexity: O(log n).
     */
    public T extractMax() {
        if (heap.isEmpty()) {
            throw new NoSuchElementException("Cannot extract from an empty MaxHeap");
        }
        T max = heap.get(0);
        int lastIndex = heap.size() - 1;
        T last = heap.remove(lastIndex);
        if (!heap.isEmpty()) {
            heap.set(0, last);
            reheapDown(0);
        }
        return max;
    }

    /**
     * Returns the maximum element without removing it. O(1).
     */
    public T peek() {
        if (heap.isEmpty()) {
            throw new NoSuchElementException("MaxHeap is empty");
        }
        return heap.get(0);
    }

    public int size() {
        return heap.size();
    }

    public boolean isEmpty() {
        return heap.isEmpty();
    }

    private void reheapUp(int index) {
        int current = index;
        while (current > 0) {
            int parent = (current - 1) / 2;
            if (comparator.compare(heap.get(current), heap.get(parent)) > 0) {
                swap(current, parent);
                current = parent;
            } else {
                break;
            }
        }
    }

    private void reheapDown(int index) {
        int current = index;
        int size = heap.size();
        while (true) {
            int left = 2 * current + 1;
            int right = 2 * current + 2;
            int largest = current;

            if (left < size && comparator.compare(heap.get(left), heap.get(largest)) > 0) {
                largest = left;
            }
            if (right < size && comparator.compare(heap.get(right), heap.get(largest)) > 0) {
                largest = right;
            }
            if (largest != current) {
                swap(current, largest);
                current = largest;
            } else {
                break;
            }
        }
    }

    private void swap(int i, int j) {
        T temp = heap.get(i);
        heap.set(i, heap.get(j));
        heap.set(j, temp);
    }
}
