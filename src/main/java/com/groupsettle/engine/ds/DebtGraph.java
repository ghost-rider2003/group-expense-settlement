package com.groupsettle.engine.ds;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;

/**
 * Weighted directed graph backed by an n x n adjacency matrix storing amounts in integer paise.
 * Implements MCAL11 Graph concepts: Adjacency Matrix representation, DFS cycle detection, and BFS traversal.
 */
public class DebtGraph {

    private final List<String> memberIds;
    private final Map<String, Integer> indexByMemberId;
    private final long[][] adjacencyMatrix;

    public DebtGraph(List<String> orderedMemberIds) {
        Objects.requireNonNull(orderedMemberIds, "orderedMemberIds must not be null");
        this.memberIds = List.copyOf(orderedMemberIds);
        this.indexByMemberId = new HashMap<>(memberIds.size() * 2);
        for (int i = 0; i < memberIds.size(); i++) {
            String id = Objects.requireNonNull(memberIds.get(i), "memberId must not be null");
            if (indexByMemberId.put(id, i) != null) {
                throw new IllegalArgumentException("Duplicate memberId in DebtGraph: " + id);
            }
        }
        int n = memberIds.size();
        this.adjacencyMatrix = new long[n][n];
    }

    /**
     * Adds a directed payment edge (fromMemberId -> toMemberId) of amountPaise.
     * Self-transfers are rejected.
     */
    public void addTransfer(String fromMemberId, String toMemberId, long amountPaise) {
        if (amountPaise <= 0) {
            throw new IllegalArgumentException("Transfer amount must be positive: " + amountPaise);
        }
        int fromIdx = indexOf(fromMemberId);
        int toIdx = indexOf(toMemberId);
        if (fromIdx == toIdx) {
            throw new IllegalArgumentException("Self-transfer is not allowed for member: " + fromMemberId);
        }
        adjacencyMatrix[fromIdx][toIdx] = Math.addExact(adjacencyMatrix[fromIdx][toIdx], amountPaise);
    }

    public long getWeight(String fromMemberId, String toMemberId) {
        return adjacencyMatrix[indexOf(fromMemberId)][indexOf(toMemberId)];
    }

    public int vertexCount() {
        return memberIds.size();
    }

    public List<String> getMemberIds() {
        return memberIds;
    }

    /**
     * Computes net flow for a member from the transfer matrix:
     * incoming (received) - outgoing (paid).
     */
    public long netFlowPaise(String memberId) {
        int idx = indexOf(memberId);
        long outgoing = 0L;
        long incoming = 0L;
        for (int i = 0; i < memberIds.size(); i++) {
            outgoing = Math.addExact(outgoing, adjacencyMatrix[idx][i]);
            incoming = Math.addExact(incoming, adjacencyMatrix[i][idx]);
        }
        return Math.subtractExact(incoming, outgoing);
    }

    /**
     * Detects whether the directed transfer graph contains any cycle using 3-color DFS
     * (0 = unvisited, 1 = visiting/in-stack, 2 = visited).
     */
    public boolean hasCycle() {
        int n = memberIds.size();
        int[] state = new int[n];
        for (int i = 0; i < n; i++) {
            if (state[i] == 0 && dfsHasCycle(i, state)) {
                return true;
            }
        }
        return false;
    }

    private boolean dfsHasCycle(int node, int[] state) {
        state[node] = 1;
        for (int next = 0; next < memberIds.size(); next++) {
            if (adjacencyMatrix[node][next] > 0) {
                if (state[next] == 1) {
                    return true;
                }
                if (state[next] == 0 && dfsHasCycle(next, state)) {
                    return true;
                }
            }
        }
        state[node] = 2;
        return false;
    }

    /**
     * Breadth-First Search (BFS) returning all member IDs reachable via positive outgoing transfers
     * starting from startMemberId (inclusive).
     */
    public List<String> bfsReachable(String startMemberId) {
        int startIdx = indexOf(startMemberId);
        boolean[] visited = new boolean[memberIds.size()];
        Queue<Integer> queue = new ArrayDeque<>();
        List<String> order = new ArrayList<>();

        visited[startIdx] = true;
        queue.add(startIdx);
        while (!queue.isEmpty()) {
            int current = queue.poll();
            order.add(memberIds.get(current));
            for (int next = 0; next < memberIds.size(); next++) {
                if (adjacencyMatrix[current][next] > 0 && !visited[next]) {
                    visited[next] = true;
                    queue.add(next);
                }
            }
        }
        return Collections.unmodifiableList(order);
    }

    private int indexOf(String memberId) {
        Integer idx = indexByMemberId.get(memberId);
        if (idx == null) {
            throw new IllegalArgumentException("Unknown memberId in DebtGraph: " + memberId);
        }
        return idx;
    }
}
