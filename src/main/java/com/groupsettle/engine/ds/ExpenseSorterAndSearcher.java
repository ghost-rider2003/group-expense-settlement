package com.groupsettle.engine.ds;

import com.groupsettle.engine.model.Expense;
import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic QuickSort and Binary Search over Expense records by amount in paise (MCAL11 Module 1).
 */
public final class ExpenseSorterAndSearcher {

    private ExpenseSorterAndSearcher() {
    }

    /**
     * Returns a new list of expenses sorted deterministically by totalAmountPaise ascending,
     * tie-broken by expense id ascending, using QuickSort.
     */
    public static List<Expense> sortByAmountAscending(List<Expense> expenses) {
        List<Expense> copy = new ArrayList<>(expenses);
        if (copy.size() > 1) {
            quickSort(copy, 0, copy.size() - 1);
        }
        return List.copyOf(copy);
    }

    /**
     * Performs Binary Search on a list already sorted by totalAmountPaise ascending.
     * Returns the index of an expense matching targetAmountPaise, or -1 if not found.
     */
    public static int binarySearchByAmount(List<Expense> sortedExpenses, long targetAmountPaise) {
        int low = 0;
        int high = sortedExpenses.size() - 1;
        while (low <= high) {
            int mid = low + (high - low) / 2;
            long midAmount = sortedExpenses.get(mid).totalAmountPaise();
            if (midAmount == targetAmountPaise) {
                return mid;
            }
            if (midAmount < targetAmountPaise) {
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return -1;
    }

    private static void quickSort(List<Expense> list, int low, int high) {
        if (low >= high) {
            return;
        }
        int pivotIndex = partition(list, low, high);
        quickSort(list, low, pivotIndex - 1);
        quickSort(list, pivotIndex + 1, high);
    }

    private static int partition(List<Expense> list, int low, int high) {
        Expense pivot = list.get(high);
        int i = low - 1;
        for (int j = low; j < high; j++) {
            if (compareExpenses(list.get(j), pivot) <= 0) {
                i++;
                swap(list, i, j);
            }
        }
        swap(list, i + 1, high);
        return i + 1;
    }

    private static int compareExpenses(Expense a, Expense b) {
        int amountCmp = Long.compare(a.totalAmountPaise(), b.totalAmountPaise());
        return amountCmp != 0 ? amountCmp : a.id().compareTo(b.id());
    }

    private static void swap(List<Expense> list, int i, int j) {
        Expense temp = list.get(i);
        list.set(i, list.get(j));
        list.set(j, temp);
    }
}
