package com.sigec.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PageQueryTest {

    @Test
    void enforcesBoundsWhitelistAndStableOrdering() {
        assertEquals("id,asc", PageQuery.of(0, 20, null, Set.of("createdAt")).sort());
        assertEquals("createdAt,desc;id,asc", PageQuery.of(2, 100, "createdAt,desc", Set.of("createdAt")).sort());
        assertThrows(IllegalArgumentException.class, () -> PageQuery.of(-1, 20, null, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> PageQuery.of(0, 101, null, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> PageQuery.of(0, 20, "secret,asc", Set.of("createdAt")));
        assertThrows(IllegalArgumentException.class, () -> PageQuery.of(0, 20, "createdAt,up", Set.of("createdAt")));
        assertEquals(4, new PageResult<>(List.of("one"), 0, 20, 4).total());
    }
}
