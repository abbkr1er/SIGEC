package com.sigec.shared;

import java.util.Set;

public record PageQuery(int page, int size, String sort) {

    public PageQuery {
        if (page < 0 || size < 1 || size > 100) {
            throw new InvalidPageException();
        }
    }

    public static PageQuery of(int page, int size, String sort, Set<String> allowedSortFields) {
        String requested = sort == null || sort.isBlank() ? "id,asc" : sort;
        String[] parts = requested.split(",", -1);
        if (parts.length != 2 || !(parts[0].equals("id") || allowedSortFields.contains(parts[0]))
                || !(parts[1].equals("asc") || parts[1].equals("desc"))) {
            throw new InvalidPageException();
        }
        String stable = parts[0].equals("id") ? requested : requested + ";id,asc";
        return new PageQuery(page, size, stable);
    }
}
