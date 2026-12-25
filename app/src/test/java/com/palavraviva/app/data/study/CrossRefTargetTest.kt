package com.palavraviva.app.data.study

import org.junit.Assert.assertEquals
import org.junit.Test

class CrossRefTargetTest {
    @Test fun preservesOrderAndExpandsSingleVerses() {
        assertEquals(
            listOf(CrossRefTarget("jr", 51, 15, 15), CrossRefTarget("pv", 8, 22, 30), CrossRefTarget("1co", 13, 4, 4)),
            CrossRefTarget.parse(" jr:51:15;pv:8:22-30; 1co:13:4 "),
        )
    }

    @Test fun ignoresInvalidItemsWithoutLosingValidNeighbors() {
        val invalid = ";;a;b:2;c:d:e;:1:2;jo:0:1;jo:1:0;jo:1:2-x;jo:1:2-;jo:1:2-3-4;jo:1:2-0;jo:1:3-2;jo:1:2147483648"
        assertEquals(listOf(CrossRefTarget("sl", 23, 1, 1)), CrossRefTarget.parse("$invalid;sl:23:1;"))
    }
}
