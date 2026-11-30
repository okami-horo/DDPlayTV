package com.xyoye.common_component.adapter

import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AdapterDiffCreatorTest {
    @Test
    fun isSameItemReturnsFalseWhenTypeMismatchEvenWithUnsafeComparator() {
        val creator = AdapterDiffCreator()
        creator.areItemsTheSame { old, new ->
            (old as DiffA).id == (new as DiffA).id
        }

        val result = creator.isSameItem(DiffA(1), DiffB(1))

        assertFalse(result)
    }

    @Test
    fun isSameContentPropagatesComparatorErrors() {
        val failure = IllegalStateException("boom")
        val creator = AdapterDiffCreator()
        creator.areContentsTheSame { old, new ->
            val oldItem = old as DiffA
            val newItem = new as DiffA
            if (oldItem.payload == "throw") {
                throw failure
            }
            oldItem.payload == newItem.payload
        }

        assertSame(
            failure,
            assertThrows(IllegalStateException::class.java) {
                creator.isSameContent(DiffA(1, "throw"), DiffA(1, "x"))
            }
        )
    }

    @Test
    fun assertionErrorsRemainVisibleForBothComparators() {
        val failure = AssertionError("broken comparator")
        val creator =
            AdapterDiffCreator().apply {
                areItemsTheSame { _, _ -> throw failure }
                areContentsTheSame { _, _ -> throw failure }
            }
        assertSame(failure, assertThrows(AssertionError::class.java) { creator.isSameItem(DiffA(1), DiffA(2)) })
        assertSame(failure, assertThrows(AssertionError::class.java) { creator.isSameContent(DiffA(1), DiffA(2)) })
    }

    @Test
    fun isSameItemStillWorksForSameTypeComparator() {
        val creator = AdapterDiffCreator()
        creator.areItemsTheSame { old, new ->
            (old as DiffA).id == (new as DiffA).id
        }

        val result = creator.isSameItem(DiffA(7), DiffA(7))

        assertTrue(result)
    }
}

private data class DiffA(
    val id: Int,
    val payload: String = "",
)

private data class DiffB(
    val id: Int,
)
