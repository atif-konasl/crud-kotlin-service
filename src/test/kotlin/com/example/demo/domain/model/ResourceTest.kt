package com.example.demo.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant

class ResourceTest {
    private val createdTime = Instant.parse("2026-10-22T10:00:00Z")
    private val patchTime = Instant.parse("2026-11-01T00:00:00Z")

    private val baseResource = Resource(
        name = "Vitals Monitor",
        description = "Room 101 monitor",
        createdAt = createdTime,
        updatedAt = createdTime,
    )

    @Nested
    inner class ResourcePatchTest {
        @Test
        fun `updates changed fields and advances updatedAt to injected now`() {
            val patched = baseResource.applyPatch(
                newName = "  Updated Monitor  ",
                newDescription = null,
                now = patchTime,
            )

            assertEquals("Updated Monitor", patched.name)
            assertEquals("Room 101 monitor", patched.description)
            assertEquals(createdTime, patched.createdAt)
            assertEquals(patchTime, patched.updatedAt)
        }
    }

    @Test
    fun `returns unchanged resource without bumping updatedAt when patch is no-op`() {
        val noOpNulls = baseResource.applyPatch(
            newName = null,
            newDescription = null,
            now = patchTime,
        )
        assertSame(baseResource, noOpNulls)
        assertEquals(createdTime, noOpNulls.updatedAt)

        val noOpSameValues = baseResource.applyPatch(
            newName = "  Vitals Monitor ",
            newDescription = "Room 101 monitor",
            now = patchTime,
        )
        assertSame(baseResource, noOpSameValues)
    }

    @Test
    fun `throws IllegalArgumentException when passing empty name`() {
        assertThrows<IllegalArgumentException> {
            baseResource.applyPatch(
                newName = "   ",
                newDescription = "new description"
            )
        }
    }

}