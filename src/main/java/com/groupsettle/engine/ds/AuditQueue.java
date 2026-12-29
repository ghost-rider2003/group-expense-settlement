package com.groupsettle.engine.ds;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Queue;

/**
 * FIFO Queue for buffering and draining ActivityEvent audit records (MCAL11 Module 3).
 *
 * @param <T> event type stored in the queue
 */
public class AuditQueue<T> {

    private final Queue<T> queue = new ArrayDeque<>();

    public void enqueue(T item) {
        queue.add(Objects.requireNonNull(item, "Queue item must not be null"));
    }

    public T dequeue() {
        if (queue.isEmpty()) {
            throw new NoSuchElementException("AuditQueue is empty");
        }
        return queue.poll();
    }

    public T peek() {
        if (queue.isEmpty()) {
            throw new NoSuchElementException("AuditQueue is empty");
        }
        return queue.peek();
    }

    public List<T> drainAll() {
        List<T> drained = new ArrayList<>(queue.size());
        while (!queue.isEmpty()) {
            drained.add(queue.poll());
        }
        return List.copyOf(drained);
    }

    public boolean isEmpty() {
        return queue.isEmpty();
    }

    public int size() {
        return queue.size();
    }
}
